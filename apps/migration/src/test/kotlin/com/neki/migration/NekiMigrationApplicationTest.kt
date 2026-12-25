package com.neki.migration

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.MigrationInfoService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.TestPropertySource

/** prod 프로필 설정 그대로 새 PostGIS DB 에 기동하면 운영 마이그레이션이 전부 적용된다. */
@SpringBootTest
@ActiveProfiles("prod")
@TestPropertySource(
    properties = [
        "JASYPT_PASSWORD=migration-test-key",
        // 빈 DB 에는 V35 시드가 찾는 브랜드가 없다. api·admin 테스트와 같은 시드를 V34 뒤에 끼운다
        "spring.flyway.locations=classpath:db/migration,classpath:db/test-migration",
    ],
)
class NekiMigrationApplicationTest {
    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { "jdbc:tc:postgis:14-3.4:///neki" }
            registry.add("spring.datasource.driver-class-name") { "org.testcontainers.jdbc.ContainerDatabaseDriver" }
            registry.add("spring.datasource.username") { "test" }
            registry.add("spring.datasource.password") { "test" }
        }
    }

    @Autowired
    private lateinit var flyway: Flyway

    @Test
    fun `기동하면 미적용 마이그레이션 없이 전부 적용한다`() {
        val info: MigrationInfoService = flyway.info()

        info.pending().toList().shouldBeEmpty()
        info.applied().toList().shouldNotBeEmpty()
    }
}
