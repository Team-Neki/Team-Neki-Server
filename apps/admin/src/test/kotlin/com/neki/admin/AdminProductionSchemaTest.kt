package com.neki.admin

import com.neki.admin.dictionary.application.AdminDictionaryFacade
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.dictionary.dto.DictionaryCommand
import com.neki.domain.user.dto.UserCommand
import com.neki.domain.user.infra.persist.jpa.JpaUserRepository
import com.neki.domain.user.service.AdminAccountService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.TestPropertySource
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 전체 운영 마이그레이션을 적용한 새 PostGIS DB에서 admin의 Flyway/Hibernate 검증과 PostgreSQL 전용 제약을 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("prod")
@TestPropertySource(
    properties = [
        "GOOGLE_CLIENT_ID=admin-schema-test",
        "GOOGLE_CLIENT_SECRET=admin-schema-test-secret",
        "JASYPT_PASSWORD=admin-schema-test-key",
        "aws.s3.access-key=admin-schema-test",
        "aws.s3.secret-key=admin-schema-test-secret",
        "aws.s3.bucket=admin-schema-test",
        "spring.flyway.locations=classpath:db/migration,classpath:db/admin-test-migration",
        "spring.flyway.baseline-on-migrate=true",
    ],
)
class AdminProductionSchemaTest {
    companion object {
        private const val JDBC_URL = "jdbc:tc:postgis:14-3.4:///neki?TC_DAEMON=true"

        init {
            Flyway.configure()
                .dataSource(JDBC_URL, "test", "test")
                .locations("classpath:db/migration", "classpath:db/admin-test-migration")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .load()
                .migrate()
        }

        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { JDBC_URL }
            registry.add("spring.datasource.driver-class-name") { "org.testcontainers.jdbc.ContainerDatabaseDriver" }
            registry.add("spring.datasource.username") { "test" }
            registry.add("spring.datasource.password") { "test" }
        }
    }

    @Autowired
    private lateinit var accounts: AdminAccountService

    @Autowired
    private lateinit var users: JpaUserRepository

    @Autowired
    private lateinit var dictionary: AdminDictionaryFacade

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    @Test
    fun contextLoads() = Unit

    @Test
    @DisplayName("같은 이메일로 동시에 최초 로그인해도 V44 partial unique 제약으로 관리 계정은 하나만 생성된다")
    fun givenConcurrentFirstLogins_whenSameEmail_thenOneAccount() {
        val email = "concurrent-${UUID.randomUUID()}@example.com"
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(8)
        try {
            val futures = (1..8).map {
                executor.submit<Long> {
                    start.await()
                    accounts.findOrCreate(UserCommand.RegisterAdminAccount(email, "동시 로그인"))
                }
            }
            start.countDown()
            val ids: List<Long> = futures.map { it.get(20, TimeUnit.SECONDS) }
            assertThat(ids.toSet()).hasSize(1)
            assertThat(users.findAll().count { it.email == email }).isEqualTo(1)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    @DisplayName("V54 는 사전 기본 카테고리를 순서대로 넣고 DICTIONARY 발행 설정을 스케줄 꺼짐으로 넣는다")
    fun givenV54_whenMigrated_thenDictionarySeeded() {
        assertThat(jdbcTemplate.queryForList("SELECT name FROM tb_dictionary_category ORDER BY id", String::class.java))
            .startsWith("브랜드", "지점명", "지하철")
        val publication: Map<String, Any?> = jdbcTemplate.queryForMap(
            "SELECT s3_prefix, schedule_enabled, schedule_interval_minutes, active_version_id FROM tb_publication " +
                "WHERE feature = 'DICTIONARY'",
        )
        assertThat(publication).containsEntry("s3_prefix", "search/dictionary")
            .containsEntry("schedule_enabled", false)
            .containsEntry("schedule_interval_minutes", 60)
            .containsEntry("active_version_id", null)
    }

    @Test
    @DisplayName("PostgreSQL 에서도 키워드·변형어 자리를 바꾸는 수정은 되고, 다른 키워드와 겹치면 UNIQUE 위반이 409 D-19 로 바뀐다")
    fun givenDictionaryTerms_whenSwappedOrCollided_thenUniqueHandled() {
        val categoryId: Long = dictionary.addCategory(DictionaryCommand.AddCategory("pg-${UUID.randomUUID()}")).id
        val keywordId: Long =
            dictionary.addKeyword(
                DictionaryCommand.AddKeyword(categoryId, "인생네컷", emptyList(), emptyList(), listOf("인네컷")),
            ).id

        val swapped = dictionary.updateKeyword(
            DictionaryCommand.UpdateKeyword(keywordId, "인네컷", emptyList(), emptyList(), listOf("인생네컷")),
        )
        assertThat(swapped.keyword).isEqualTo("인네컷")
        assertThat(swapped.abbreviations).containsExactly("인생네컷")
        assertThatThrownBy {
            dictionary.addKeyword(
                DictionaryCommand.AddKeyword(categoryId, "인생네컷", emptyList(), emptyList(), emptyList()),
            )
        }.isInstanceOfSatisfying(BusinessException::class.java) {
            assertThat(it.resultCode).isEqualTo(ResultCode.CONFLICT_DICTIONARY_TERM)
        }

        // 키워드를 지우면 변형어도 함께 지워진다
        dictionary.deleteKeyword(DictionaryCommand.DeleteKeyword(keywordId))
        assertThat(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_dictionary_term WHERE category_id = ?",
                Long::class.java,
                categoryId,
            ),
        ).isZero()
    }
}
