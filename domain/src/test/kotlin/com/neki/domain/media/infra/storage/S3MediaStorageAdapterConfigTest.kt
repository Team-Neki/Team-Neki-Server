package com.neki.domain.media.infra.storage

import com.neki.config.aws.S3MediaStorageConfig
import com.neki.config.aws.S3Properties
import com.neki.domain.media.external.MediaStorage
import com.neki.domain.media.infra.storage.s3.S3MediaStorageAdapterConfig
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import software.amazon.awssdk.services.s3.S3Client
import java.time.Duration
import java.util.function.Supplier

/**
 * 테스트 프로파일은 S3 설정(!test)을 띄우지 않으므로, 운영 프로파일의 S3Client 빈 두 개가 충돌 없이 엮이는지 여기서 확인한다
 */
class S3MediaStorageAdapterConfigTest :
    FunSpec({

        test("스트림 전용 S3Client 가 있어도 타입으로 받는 S3Client 는 기본 클라이언트로 풀리고 MediaStorage 가 만들어진다") {
            ApplicationContextRunner()
                .withBean(
                    S3Properties::class.java,
                    Supplier {
                        S3Properties(
                            accessKey = "access",
                            secretKey = "secret",
                            region = "ap-northeast-2",
                            bucket = "bucket",
                            presignedUrlExpiration = Duration.ofMinutes(5),
                        )
                    },
                )
                .withBean(MeterRegistry::class.java, Supplier { SimpleMeterRegistry() })
                .withUserConfiguration(S3MediaStorageConfig::class.java, S3MediaStorageAdapterConfig::class.java)
                .run { context ->
                    context.startupFailure.shouldBeNull()
                    context.getBeansOfType(S3Client::class.java).size shouldBe 2
                    context.getBean(S3Client::class.java) shouldBeSameInstanceAs context.getBean("s3Client")
                    context.getBean(MediaStorage::class.java).shouldNotBeNull()
                }
        }
    })
