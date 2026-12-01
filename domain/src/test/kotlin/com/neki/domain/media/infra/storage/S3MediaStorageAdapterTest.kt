package com.neki.domain.media.infra.storage

import com.neki.config.aws.S3Properties
import com.neki.domain.media.infra.storage.s3.S3MediaStorageAdapter
import com.neki.domain.media.models.StoredObjectStream
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.micrometer.core.instrument.Timer
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import software.amazon.awssdk.core.ResponseBytes
import software.amazon.awssdk.core.ResponseInputStream
import software.amazon.awssdk.core.exception.ApiCallTimeoutException
import software.amazon.awssdk.http.AbortableInputStream
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectResponse
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectResponse
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.S3Exception
import java.time.Duration

/**
 * fileName       : S3MediaStorageAdapterTest
 * author         : koo
 * date           : 2026. 10. 02.
 * description    : S3MediaStorageAdapter 의 S3 조회 구간 Timer 기록 테스트
 */
class S3MediaStorageAdapterTest :
    FunSpec({

        lateinit var s3Client: S3Client
        lateinit var streamS3Client: S3Client
        lateinit var meterRegistry: SimpleMeterRegistry
        lateinit var adapter: S3MediaStorageAdapter

        beforeTest {
            s3Client = mockk()
            streamS3Client = mockk()
            meterRegistry = SimpleMeterRegistry()
            adapter = S3MediaStorageAdapter(
                s3Client = s3Client,
                streamS3Client = streamS3Client,
                s3Presigner = mockk(),
                props = S3Properties(
                    accessKey = "access",
                    secretKey = "secret",
                    region = "ap-northeast-2",
                    bucket = "bucket",
                    presignedUrlExpiration = Duration.ofMinutes(5),
                ),
                meterRegistry = meterRegistry,
            )
        }

        test("S3 조회 시간을 미디어 타입 태그로 기록한다") {
            val data = byteArrayOf(1, 2, 3)
            every { s3Client.getObjectAsBytes(any<GetObjectRequest>()) } returns
                ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), data)

            adapter.fetchBinaryByKey("photo-booth/1/a.jpg") shouldBe data

            val timer: Timer = meterRegistry.get("media.storage.fetch").tag("type", "photo-booth").timer()
            timer.count() shouldBe 1
        }

        test("openBinaryByKey 는 스트림 전용 클라이언트로 연 S3 스트림을 그대로 넘기고, 응답 헤더까지의 시간을 별도 타이머에 기록한다") {
            val data = byteArrayOf(1, 2, 3)
            every { streamS3Client.getObject(any<GetObjectRequest>()) } returns ResponseInputStream(
                GetObjectResponse.builder().contentLength(data.size.toLong()).build(),
                AbortableInputStream.create(data.inputStream()),
            )

            val stream: StoredObjectStream = adapter.openBinaryByKey("photo-booth/1/a.jpg")

            stream.size shouldBe 3L
            stream.content.readBytes() shouldBe data
            meterRegistry.get("media.storage.open").tag("type", "photo-booth").timer().count() shouldBe 1
            meterRegistry.find("media.storage.fetch").timer().shouldBeNull()
            verify(exactly = 0) { s3Client.getObject(any<GetObjectRequest>()) }
        }

        test("openBinaryByKey 도 호출 timeout 으로 잘리면 timeout 카운터에 남긴다") {
            every { streamS3Client.getObject(any<GetObjectRequest>()) } throws
                ApiCallTimeoutException.builder().message("timeout").build()

            shouldThrow<ApiCallTimeoutException> { adapter.openBinaryByKey("photo-booth/1/slow.jpg") }

            meterRegistry.get("media.storage.fetch.timeout").tag("type", "photo-booth").counter().count() shouldBe 1.0
            meterRegistry.find("media.storage.open").timer().shouldBeNull()
        }

        test("실패한 조회는 기록하지 않는다") {
            every { s3Client.getObjectAsBytes(any<GetObjectRequest>()) } throws
                NoSuchKeyException.builder().message("missing").build()

            shouldThrow<NoSuchKeyException> { adapter.fetchBinaryByKey("photo-booth/1/missing.jpg") }

            meterRegistry.find("media.storage.fetch").timer().shouldBeNull()
        }

        test("호출 timeout 으로 잘린 조회는 timeout 카운터에 남기고 예외를 그대로 던진다") {
            every { s3Client.getObjectAsBytes(any<GetObjectRequest>()) } throws
                ApiCallTimeoutException.builder().message("timeout").build()

            shouldThrow<ApiCallTimeoutException> { adapter.fetchBinaryByKey("photo-booth/1/slow.jpg") }

            meterRegistry.get("media.storage.fetch.timeout").tag("type", "photo-booth").counter().count() shouldBe 1.0
            meterRegistry.find("media.storage.fetch").timer().shouldBeNull()
        }

        test("inspect 는 크기를 HEAD 로 읽고 앞 12바이트만 range GET 으로 받는다") {
            val webpHead = "RIFF".toByteArray() + byteArrayOf(0, 0, 0, 0) + "WEBP".toByteArray()
            every { s3Client.headObject(any<HeadObjectRequest>()) } returns
                HeadObjectResponse.builder().contentLength(2048).build()
            val request = slot<GetObjectRequest>()
            every { s3Client.getObjectAsBytes(capture(request)) } returns
                ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), webpHead)

            val stored = adapter.inspect("pose/a.webp")!!

            stored.size shouldBe 2048
            stored.hasSignatureOf("image/webp") shouldBe true
            request.captured.key() shouldBe "pose/a.webp"
            request.captured.range() shouldBe "bytes=0-11"
        }

        test("inspect 는 객체가 없으면(NoSuchKey, 404) null 이고 그 밖의 S3 오류는 던진다") {
            every { s3Client.headObject(any<HeadObjectRequest>()) } throws
                NoSuchKeyException.builder().message("missing").build()
            adapter.inspect("pose/missing.webp").shouldBeNull()

            every { s3Client.headObject(any<HeadObjectRequest>()) } throws
                S3Exception.builder().statusCode(404).message("not found").build()
            adapter.inspect("pose/missing.webp").shouldBeNull()

            every { s3Client.headObject(any<HeadObjectRequest>()) } throws
                S3Exception.builder().statusCode(403).message("forbidden").build()
            shouldThrow<S3Exception> { adapter.inspect("pose/forbidden.webp") }
        }

        test("inspect 는 크기 0 인 객체면 GET 하지 않는다") {
            every { s3Client.headObject(any<HeadObjectRequest>()) } returns
                HeadObjectResponse.builder().contentLength(0).build()

            adapter.inspect("pose/empty.webp")!!.size shouldBe 0

            verify(exactly = 0) { s3Client.getObjectAsBytes(any<GetObjectRequest>()) }
        }
    })
