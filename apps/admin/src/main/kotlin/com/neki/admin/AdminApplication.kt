package com.neki.admin

import com.neki.config.aws.S3Properties
import com.neki.domain.collaboration.infra.persist.CollaborationRepositoryAdapter
import com.neki.domain.collaboration.infra.persist.jpa.CollaborationQueryRepository
import com.neki.domain.dictionary.infra.persist.DictionaryRepositoryAdapter
import com.neki.domain.dictionary.infra.persist.jpa.DictionaryQueryRepository
import com.neki.domain.map.infra.persist.BrandReferenceRepositoryAdapter
import com.neki.domain.map.infra.persist.BrandRepositoryAdapter
import com.neki.domain.map.infra.persist.ManualPhotoBoothRepositoryAdapter
import com.neki.domain.map.infra.persist.PhotoBoothRepositoryAdapter
import com.neki.domain.map.infra.persist.jpa.BrandQueryRepository
import com.neki.domain.map.infra.persist.jpa.ManualPhotoBoothQueryRepository
import com.neki.domain.map.infra.persist.jpa.PhotoBoothQueryRepository
import com.neki.domain.media.infra.persist.MediaRepositoryAdapter
import com.neki.domain.media.infra.storage.fake.FakeMediaStorageConfig
import com.neki.domain.media.infra.storage.s3.S3MediaStorageAdapterConfig
import com.neki.domain.media.service.MediaService
import com.neki.domain.pose.infra.persist.PoseRepositoryAdapter
import com.neki.domain.pose.infra.persist.jpa.PosesQueryRepository
import com.neki.domain.publication.infra.persist.PublicationRepositoryAdapter
import com.neki.domain.publication.infra.storage.fake.FakePublicationStorageConfig
import com.neki.domain.publication.infra.storage.s3.S3PublicationStorageAdapter
import com.neki.domain.user.infra.persist.UserRepositoryAdapter
import com.neki.domain.user.service.AdminAccountService
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.autoconfigure.domain.EntityScan
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.data.jpa.repository.config.EnableJpaRepositories
import org.springframework.scheduling.annotation.EnableScheduling

// :core 와 :domain 은 com.neki.admin 밖에 있으므로, admin 이 실제로 쓰는 범위만 지정한다.
// :domain 은 스캔하지 않는다. 전체를 열면 인프라 모듈을 요구하는 다른 도메인 서비스까지 딸려 와 기동이 실패한다.
// 도메인 서비스는 각 기능의 설정 클래스에 명시적으로 등록한다.
@SpringBootApplication(
    scanBasePackages = [
        "com.neki.admin",
        "com.neki.core",
        "com.neki.config.postgres",
        "com.neki.config.jasypt",
        "com.neki.config.aws",
    ],
)
// 영속성 어댑터는 모두 :domain 에 있다. admin 이 쓰는 도메인의 JPA 리포지터리만 등록하고 어댑터는 @Import 로 가져온다.
@EntityScan("com.neki.domain", "com.neki.core")
@EnableJpaRepositories(
    "com.neki.domain.user.infra.persist.jpa",
    "com.neki.domain.media.infra.persist.jpa",
    "com.neki.domain.map.infra.persist.jpa",
    "com.neki.domain.pose.infra.persist.jpa",
    "com.neki.domain.dictionary.infra.persist.jpa",
    "com.neki.domain.publication.infra.persist.jpa",
    "com.neki.domain.collaboration.infra.persist.jpa",
)
@EnableConfigurationProperties(S3Properties::class)
@Import(
    S3MediaStorageAdapterConfig::class,
    FakeMediaStorageConfig::class,
    MediaRepositoryAdapter::class,
    MediaService::class,
    UserRepositoryAdapter::class,
    AdminAccountService::class,
    BrandRepositoryAdapter::class,
    BrandQueryRepository::class,
    BrandReferenceRepositoryAdapter::class,
    ManualPhotoBoothRepositoryAdapter::class,
    ManualPhotoBoothQueryRepository::class,
    PhotoBoothRepositoryAdapter::class,
    PhotoBoothQueryRepository::class,
    PoseRepositoryAdapter::class,
    PosesQueryRepository::class,
    DictionaryRepositoryAdapter::class,
    DictionaryQueryRepository::class,
    PublicationRepositoryAdapter::class,
    CollaborationRepositoryAdapter::class,
    CollaborationQueryRepository::class,
    S3PublicationStorageAdapter::class,
    FakePublicationStorageConfig::class,
)
// 발행 정합 맞추기(PublicationReconcileScheduler)
@EnableScheduling
class AdminApplication {
    // 공유 DB DDL은 apps/migration Job만 적용한다. 미적용·불일치 스키마에서는 admin 기동을 거부한다.
    @Bean
    fun flywayValidateOnly(): FlywayMigrationStrategy = FlywayMigrationStrategy { it.validate() }
}

fun main(args: Array<String>) {
    runApplication<AdminApplication>(*args)
}
