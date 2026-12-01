package com.neki.domain.publication.infra.storage.s3

import com.neki.config.aws.S3Properties
import com.neki.domain.publication.external.PublicationStorage
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception

/**
 * 발행 본문을 aws.s3.bucket 에 올린다. S3Client 는 :modules:aws 의 S3MediaStorageConfig 것을 함께 쓴다.
 */
@Profile("!test")
@Component
class S3PublicationStorageAdapter(private val s3Client: S3Client, private val props: S3Properties) :
    PublicationStorage {

    override fun put(key: String, body: ByteArray, contentType: String, sha256: String) {
        val request: PutObjectRequest = PutObjectRequest.builder()
            .bucket(props.bucket)
            .key(key)
            .contentType(contentType)
            .metadata(mapOf(SHA256_METADATA to sha256))
            .build()
        s3Client.putObject(request, RequestBody.fromBytes(body))
    }

    // 객체가 없으면(404) null, 그 밖의 S3 오류는 던진다
    override fun headSha256(key: String): String? = try {
        s3Client.headObject(HeadObjectRequest.builder().bucket(props.bucket).key(key).build())
            .metadata()[SHA256_METADATA]
    } catch (_: NoSuchKeyException) {
        null
    } catch (e: S3Exception) {
        if (e.statusCode() == 404) null else throw e
    }

    companion object {
        private const val SHA256_METADATA = "sha256"
    }
}
