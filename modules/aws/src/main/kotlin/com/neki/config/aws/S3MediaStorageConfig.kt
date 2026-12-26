package com.neki.config.aws

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.context.annotation.Profile
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import java.net.URI
import java.time.Duration

/**
 * fileName       : MediaStorageConfig
 * author         : koo
 * date           : 2025. 12. 19. 오전 2:40
 * description    : ObjectStorage 설정
 */
@Profile("!test")
@Configuration
class S3MediaStorageConfig(private val s3Props: S3Properties) {

    @Primary
    @Bean
    fun s3Client(): S3Client = buildS3Client()

    // 이미지 프록시 스트림 전용. 스트림은 클라이언트가 본문을 다 받을 때까지 S3 커넥션을 쥐므로, 느린 클라이언트가 몰려
    // 이 커넥션 풀(기본 50)이 바닥나도 업로드 확정·삭제·캐시 미스 조회는 기본 클라이언트의 풀을 쓰게 나눈다
    @Bean(IMAGE_STREAM_S3_CLIENT)
    fun imageStreamS3Client(): S3Client = buildS3Client()

    private fun buildS3Client(): S3Client {
        val credentials = AwsBasicCredentials.create(
            s3Props.accessKey,
            s3Props.secretKey,
        )

        val builder = S3Client.builder()
            .region(Region.of(s3Props.region))
            .credentialsProvider(StaticCredentialsProvider.create(credentials))
            // 이미지 프록시는 Tomcat 스레드를, 어드민 업로드 확정은 트랜잭션의 DB 커넥션을 쥔 채 S3 를 기다린다. 기본값은 호출 전체 상한이
            // 없어 S3 가 느려지면 소켓 30초 x 재시도만큼 붙잡히므로 상한을 둔다. 운영 media.storage.fetch 14일치(2026-11-30)에서
            // pose·logo 는 전부 1.4초 이하, photo-booth 는 최대 7.2초였다. 시도 8초는 이 꼬리를 자르지 않는 값이고, 전체 10초는
            // 빠르게 실패한 시도(5xx 등)를 한 번 더 시도할 여유다. 어드민 확정의 HEAD 와 12바이트 범위 GET 은 이 상한에 한참 못 미친다
            .overrideConfiguration {
                it.apiCallAttemptTimeout(Duration.ofSeconds(8))
                    .apiCallTimeout(Duration.ofSeconds(10))
            }

        // LocalStack을 위한 엔드포인트 설정
        s3Props.endpoint?.let {
            builder.endpointOverride(URI.create(it))
                .forcePathStyle(true) // LocalStack은 path-style 필수
        }

        return builder.build()
    }

    @Bean
    fun s3Presigner(): S3Presigner {
        val credentials = AwsBasicCredentials.create(
            s3Props.accessKey,
            s3Props.secretKey,
        )

        val builder = S3Presigner.builder()
            .region(Region.of(s3Props.region))
            .credentialsProvider(StaticCredentialsProvider.create(credentials))

        // LocalStack을 위한 엔드포인트 설정
        s3Props.endpoint?.let {
            builder.endpointOverride(URI.create(it))
                .serviceConfiguration(
                    S3Configuration.builder()
                        .pathStyleAccessEnabled(true) // LocalStack은 path-style 필수
                        .build(),
                )
        }

        return builder.build()
    }

    companion object {
        const val IMAGE_STREAM_S3_CLIENT = "imageStreamS3Client"
    }
}
