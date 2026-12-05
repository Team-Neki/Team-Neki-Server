package com.neki.domain.media.infra.storage.s3

import com.neki.config.aws.S3MediaStorageConfig
import com.neki.config.aws.S3Properties
import com.neki.domain.media.external.MediaStorage
import io.micrometer.core.instrument.MeterRegistry
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.presigner.S3Presigner

/**
 * fileName       : S3MediaStorageAdapterConfig
 * author         : koo
 * description    : S3 연결 빈(S3Client/S3Presigner)을 사용해 MediaStoragePort 어댑터를 와이어링.
 *                  연결설정(S3MediaStorageConfig)은 :modules:aws 에 위치.
 */
@Profile("!test")
@Configuration
class S3MediaStorageAdapterConfig(private val s3Props: S3Properties) {

    @Bean
    fun mediaStorage(
        s3Client: S3Client,
        @Qualifier(S3MediaStorageConfig.IMAGE_STREAM_S3_CLIENT) streamS3Client: S3Client,
        s3Presigner: S3Presigner,
        meterRegistry: MeterRegistry,
    ): MediaStorage = S3MediaStorageAdapter(
        s3Client = s3Client,
        streamS3Client = streamS3Client,
        s3Presigner = s3Presigner,
        props = s3Props,
        meterRegistry = meterRegistry,
    )
}
