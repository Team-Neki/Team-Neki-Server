package com.neki.domain.media.infra.storage.s3

import com.neki.config.aws.S3Properties
import com.neki.domain.media.external.MediaStorage
import com.neki.domain.media.models.MediaRef
import com.neki.domain.media.models.MediaStorageUploadTicket
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.StoredObject
import com.neki.domain.media.models.StoredObjectStream
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import software.amazon.awssdk.core.ResponseBytes
import software.amazon.awssdk.core.ResponseInputStream
import software.amazon.awssdk.core.exception.ApiCallAttemptTimeoutException
import software.amazon.awssdk.core.exception.ApiCallTimeoutException
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectResponse
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectResponse
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest
import java.time.Instant

/**
 * fileName       : S3MediaStorage
 * author         : koo
 * date           : 2025. 12. 19. 오전 2:40
 * description    : 이미지 업로드(MediaStorage) S3 구현체
 */
class S3MediaStorageAdapter(
    private val s3Client: S3Client,
    // openBinaryByKey 전용. 커넥션 풀을 나눠 스트림이 풀을 다 써도 다른 S3 호출이 막히지 않게 한다 (S3MediaStorageConfig)
    private val streamS3Client: S3Client,
    private val s3Presigner: S3Presigner,
    private val props: S3Properties,
    private val meterRegistry: MeterRegistry,
) : MediaStorage {

    override fun deleteByKey(key: String) {
        s3Client.deleteObject {
            it.bucket(props.bucket).key(key)
        }
    }

    override fun findByKey(key: String): String = "${props.baseUrl}/$key"

    override fun fetchBinaryByKey(key: String): ByteArray {
        val responseBytes: ResponseBytes<GetObjectResponse> =
            timed(FETCH_METRIC, key) { s3Client.getObjectAsBytes(getObjectRequest(key)) }
        // SDK 가 받은 배열을 복사하지 않고 넘긴다 (asByteArray 는 한 벌 더 복사한다). 받은 쪽은 배열을 고치지 않는다
        return responseBytes.asByteArrayUnsafe()
    }

    // 본문은 받는 쪽이 응답으로 흘려보내며 읽으므로 S3 가 응답 헤더를 줄 때까지만 잴 수 있다. 본문까지 재는 media.storage.fetch 와
    // 섞이지 않게 이름을 나누고, 본문을 포함한 전체 시간은 http.server.requests 로 본다.
    // S3MediaStorageConfig 의 호출 상한도 헤더까지만 걸리고, 본문 읽기는 HTTP 클라이언트의 소켓 읽기 timeout 이 막는다
    override fun openBinaryByKey(key: String): StoredObjectStream {
        val stream: ResponseInputStream<GetObjectResponse> =
            timed(OPEN_METRIC, key) { streamS3Client.getObject(getObjectRequest(key)) }
        return StoredObjectStream(stream.response().contentLength(), stream)
    }

    private fun getObjectRequest(key: String): GetObjectRequest = GetObjectRequest.builder()
        .bucket(props.bucket)
        .key(key)
        .build()

    // http.server.requests 는 클라이언트로 바이트를 쓰는 시간까지 포함하므로 S3 조회 구간만 따로 잰다.
    // 실패한 조회는 기록하지 않는다 (NoSuchKey 처럼 빠르게 끝나는 실패가 분포를 끌어내리지 않게)
    // 대신 호출 timeout 으로 잘린 조회는 타이머 분포에 안 보이므로 따로 센다 (S3MediaStorageConfig 의 상한)
    private fun <T> timed(metric: String, key: String, call: () -> T): T {
        val sample: Timer.Sample = Timer.start(meterRegistry)
        val result: T = try {
            call()
        } catch (e: ApiCallTimeoutException) {
            countFetchTimeout(key)
            throw e
        } catch (e: ApiCallAttemptTimeoutException) {
            countFetchTimeout(key)
            throw e
        }
        sample.stop(timer(metric, key))
        return result
    }

    private fun countFetchTimeout(key: String) {
        meterRegistry.counter(FETCH_TIMEOUT_METRIC, "type", typeTag(key)).increment()
    }

    private fun typeTag(key: String): String = MediaType.fromObjectKey(key)?.prefix ?: "unknown"

    private fun timer(metric: String, key: String): Timer = Timer.builder(metric)
        .tag("type", typeTag(key))
        .publishPercentileHistogram()
        .register(meterRegistry)

    override fun findAll(prefix: String): List<MediaRef> {
        val request = ListObjectsV2Request.builder()
            .bucket(props.bucket)
            .prefix(prefix)
            .build()

        val response = s3Client.listObjectsV2(request)

        return response.contents()
            .map { s3Object ->
                MediaRef(
                    key = s3Object.key(),
                    url = "${props.baseUrl}/${s3Object.key()}",
                    type = MediaType.valueOf(s3Object.key().substringBefore("/").uppercase()),
                )
            }
    }

    override fun exists(key: String): Boolean = headOrNull(key) != null

    override fun inspect(key: String): StoredObject? {
        val size: Long = headOrNull(key)?.contentLength() ?: return null
        if (size == 0L) return StoredObject(0, ByteArray(0))
        // 형식 판별에 필요한 앞부분만 받는다 (객체가 이보다 짧으면 S3 가 있는 만큼만 준다)
        val request: GetObjectRequest = GetObjectRequest.builder()
            .bucket(props.bucket)
            .key(key)
            .range("bytes=0-${StoredObject.HEAD_BYTES - 1}")
            .build()
        return StoredObject(size, s3Client.getObjectAsBytes(request).asByteArray())
    }

    // 객체가 없으면(404) null, 그 밖의 S3 오류는 던진다
    private fun headOrNull(key: String): HeadObjectResponse? = try {
        s3Client.headObject(HeadObjectRequest.builder().bucket(props.bucket).key(key).build())
    } catch (_: NoSuchKeyException) {
        null
    } catch (e: S3Exception) {
        if (e.statusCode() == 404) null else throw e
    }

    override fun generateUploadTicket(key: String, contentType: String): MediaStorageUploadTicket {
        val putObjectRequest = PutObjectRequest.builder()
            .bucket(props.bucket)
            .key(key)
            .contentType(contentType)
            .build()

        val presignRequest = PutObjectPresignRequest.builder()
            .signatureDuration(props.presignedUrlExpiration)
            .putObjectRequest(putObjectRequest)
            .build()

        val presignedRequest = s3Presigner.presignPutObject(presignRequest)

        return MediaStorageUploadTicket(
            url = presignedRequest.url().toString(),
            method = "PUT",
            expiresAt = Instant.now().plus(props.presignedUrlExpiration),
            contentType = contentType,
        )
    }

    companion object {
        private const val FETCH_METRIC = "media.storage.fetch"
        private const val OPEN_METRIC = "media.storage.open"
        private const val FETCH_TIMEOUT_METRIC = "media.storage.fetch.timeout"
    }
}
