package com.neki.api.e2e.notification

import com.neki.api.e2e.E2ETestBase
import com.neki.domain.notification.models.MessageTone
import com.neki.domain.notification.models.NotificationLog
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.PushSendStatus
import com.neki.domain.notification.repository.NotificationLogRepository
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.io.ClassPathResource
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.ConnectionCallback
import org.springframework.test.context.ActiveProfiles
import java.nio.charset.StandardCharsets
import java.sql.Statement
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

/**
 * fileName       : NotificationLogPersistenceTest
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : V55 notification_log 스키마 계약과 NotificationLog 저장/중복 키 조회 검증 (Testcontainers + Flyway)
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT) // 다른 E2E 와 컨텍스트를 공유한다
class NotificationLogPersistenceTest : E2ETestBase() {

    @Autowired
    private lateinit var notificationLogRepository: NotificationLogRepository

    private val userId: Long = 1L
    private val businessDate: LocalDate = LocalDate.of(2026, 12, 10)

    // timestamptz(6) 는 마이크로초까지 담는다. 그보다 작은 단위는 PostgreSQL 이 반올림하므로 마이크로초 값으로 고정한다
    private val sentAt: Instant = Instant.parse("2026-12-10T01:02:03.123456Z")

    private fun log(
        userId: Long = this.userId,
        type: NotificationType = NotificationType.WEEKLY_REMINDER,
        businessDate: LocalDate = this.businessDate,
        sendStatus: PushSendStatus = PushSendStatus.SUCCESS,
    ): NotificationLog = NotificationLog(
        userId = userId,
        notificationType = type,
        messageTone = MessageTone.FRIENDLY,
        variableApplied = true,
        title = "제목",
        body = "본문",
        businessDate = businessDate,
        sendStatus = sendStatus,
        sentAt = sentAt,
    )

    private fun v55Sql(): String = ClassPathResource("db/migration/V55__create_notification_log_table.sql")
        .getContentAsString(StandardCharsets.UTF_8)

    private fun countLogs(): Long =
        jdbcTemplate.queryForObject("SELECT count(*) FROM notification_log", Long::class.java)!!

    @Test
    @DisplayName("저장하면 enum 은 상수명으로, sent_at 은 마이크로초까지 그대로 저장된다")
    fun givenLog_whenSave_thenRawColumnsStored() {
        // given
        val log: NotificationLog = log(sendStatus = PushSendStatus.FAILED)

        // when
        val saved: NotificationLog = notificationLogRepository.save(log)

        // then
        val row: Map<String, Any?> = jdbcTemplate.queryForMap(
            "SELECT * FROM notification_log WHERE id = ?",
            saved.id,
        )
        row["user_id"] shouldBe userId
        row["notification_type"] shouldBe "WEEKLY_REMINDER"
        row["message_tone"] shouldBe "FRIENDLY"
        row["fcm_result"] shouldBe "FAILED"
        row["variable_applied"] shouldBe true
        row["title"] shouldBe "제목"
        row["body"] shouldBe "본문"
        jdbcTemplate.queryForObject(
            "SELECT business_date FROM notification_log WHERE id = ?",
            LocalDate::class.java,
            saved.id,
        ) shouldBe businessDate
        jdbcTemplate.queryForObject(
            "SELECT sent_at FROM notification_log WHERE id = ?",
            OffsetDateTime::class.java,
            saved.id,
        )!!.toInstant() shouldBe sentAt
    }

    @Test
    @DisplayName("exists 는 (user_id, notification_type, business_date) 가 모두 같을 때만 true 다")
    fun givenSavedLog_whenExists_thenTrueOnlyForSameKey() {
        // given
        notificationLogRepository.save(log())

        // when & then
        notificationLogRepository.exists(userId, NotificationType.WEEKLY_REMINDER, businessDate) shouldBe true
        notificationLogRepository.exists(2L, NotificationType.WEEKLY_REMINDER, businessDate) shouldBe false
        notificationLogRepository.exists(userId, NotificationType.WEEKEND_EXPLORE, businessDate) shouldBe false
        notificationLogRepository.exists(
            userId,
            NotificationType.WEEKLY_REMINDER,
            businessDate.plusDays(1),
        ) shouldBe false
    }

    @Test
    @DisplayName("FAILED, SKIPPED 로 남은 키도 exists 가 true 다")
    fun givenFailedAndSkippedLogs_whenExists_thenTrue() {
        // given
        notificationLogRepository.save(log(userId = 1L, sendStatus = PushSendStatus.FAILED))
        notificationLogRepository.save(log(userId = 2L, sendStatus = PushSendStatus.SKIPPED))

        // when & then
        notificationLogRepository.exists(1L, NotificationType.WEEKLY_REMINDER, businessDate) shouldBe true
        notificationLogRepository.exists(2L, NotificationType.WEEKLY_REMINDER, businessDate) shouldBe true
    }

    @Test
    @DisplayName("같은 키를 두 번 저장하면 unique 위반이다")
    fun givenSameKeyTwice_whenSave_thenViolation() {
        // given
        notificationLogRepository.save(log())

        // when & then
        assertThrows<DataIntegrityViolationException> {
            notificationLogRepository.save(log(sendStatus = PushSendStatus.FAILED))
        }
    }

    @Test
    @DisplayName("같은 유저와 날짜라도 notification_type 이 다르면 둘 다 저장된다")
    fun givenDifferentType_whenSave_thenBothStored() {
        // given
        notificationLogRepository.save(log(type = NotificationType.WEEKLY_REMINDER))

        // when
        notificationLogRepository.save(log(type = NotificationType.HOLIDAY_EXPLORE))

        // then
        countLogs() shouldBe 2L
    }

    @Test
    @DisplayName("V55 가 만든 컬럼, unique 제약, 인덱스가 Notification V1 과 같다")
    fun givenFlywayMigrated_whenReadCatalog_thenMatchesV1Contract() {
        // given
        val expectedColumns: List<List<Any?>> = listOf(
            listOf("id", "bigint", null, "NO"),
            listOf("user_id", "bigint", null, "NO"),
            listOf("notification_type", "character varying", 32, "NO"),
            listOf("message_tone", "character varying", 16, "NO"),
            listOf("variable_applied", "boolean", null, "NO"),
            listOf("title", "character varying", 255, "NO"),
            listOf("body", "character varying", 500, "NO"),
            listOf("business_date", "date", null, "NO"),
            listOf("fcm_result", "character varying", 16, "NO"),
            listOf("sent_at", "timestamp with time zone", null, "NO"),
        )

        // when
        val columns: List<List<Any?>> = jdbcTemplate.query(
            """
            SELECT column_name, data_type, character_maximum_length, is_nullable
            FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'notification_log'
            ORDER BY ordinal_position
            """.trimIndent(),
        ) { rs, _ ->
            listOf(
                rs.getString("column_name"),
                rs.getString("data_type"),
                rs.getObject("character_maximum_length") as Int?,
                rs.getString("is_nullable"),
            )
        }
        val sentAtPrecision: Int? = jdbcTemplate.queryForObject(
            """
            SELECT datetime_precision FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'notification_log' AND column_name = 'sent_at'
            """.trimIndent(),
            Int::class.java,
        )
        val uniqueConstraintType: String? = jdbcTemplate.queryForObject(
            """
            SELECT contype::text FROM pg_constraint
            WHERE conname = 'uq_notification_log_user_type_date'
              AND conrelid = 'public.notification_log'::regclass
            """.trimIndent(),
            String::class.java,
        )
        val uniqueColumns: String? = jdbcTemplate.queryForObject(
            "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND indexname = 'uq_notification_log_user_type_date'",
            String::class.java,
        )
        val businessDateIndex: String? = jdbcTemplate.queryForObject(
            "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND indexname = 'ix_notification_log_business_date'",
            String::class.java,
        )

        // then
        columns shouldBe expectedColumns
        sentAtPrecision shouldBe 6
        uniqueConstraintType shouldBe "u"
        uniqueColumns!!.substringAfter("USING btree ") shouldBe "(user_id, notification_type, business_date)"
        businessDateIndex!!.substringAfter("USING btree ") shouldBe "(business_date)"
    }

    @Test
    @DisplayName("V55 를 같은 소유자로 다시 실행해도 실패하지 않고 기존 행을 보존한다")
    fun givenExistingTable_whenRerunV55AsOwner_thenNoErrorAndRowsKept() {
        // given
        notificationLogRepository.save(log())

        // when & then
        shouldNotThrowAny { jdbcTemplate.execute(v55Sql()) }
        countLogs() shouldBe 1L
    }

    @Test
    @DisplayName("테이블 소유자가 아닌 계정이 V55 를 다시 실행해도 실패하지 않는다")
    fun givenTableOwnedByOtherRole_whenRerunV55_thenNoError() {
        // given
        // 운영에서 Notification 앱 계정이 만든 테이블에 Server 계정이 V55 를 실행하는 상황을 별도 스키마에서 재현한다
        val schema: String = "v55_test_" + UUID.randomUUID().toString().replace("-", "")
        val v55: String = v55Sql()

        // when
        val result: Pair<String, Long> = jdbcTemplate.execute(
            ConnectionCallback { connection ->
                connection.createStatement().use { statement ->
                    try {
                        statement.execute(
                            """
                            DO $$
                            BEGIN
                                IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'v55_owner') THEN
                                    CREATE ROLE v55_owner NOLOGIN;
                                END IF;
                                IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'v55_server') THEN
                                    CREATE ROLE v55_server NOLOGIN;
                                END IF;
                            END
                            $$
                            """.trimIndent(),
                        )
                        statement.execute("CREATE SCHEMA $schema")
                        statement.execute("GRANT USAGE, CREATE ON SCHEMA $schema TO v55_owner, v55_server")
                        statement.execute("SET search_path TO $schema")

                        statement.execute("SET ROLE v55_owner")
                        statement.execute(v55)
                        statement.execute("RESET ROLE")

                        statement.execute("SET ROLE v55_server")
                        shouldNotThrowAny { statement.execute(v55) }
                        statement.execute("RESET ROLE")

                        statement.queryString(
                            "SELECT tableowner FROM pg_tables WHERE schemaname = '$schema' AND tablename = 'notification_log'",
                        ) to statement.queryString(
                            """
                            SELECT count(*) FROM pg_indexes
                            WHERE schemaname = '$schema' AND indexname = 'ix_notification_log_business_date'
                            """.trimIndent(),
                        ).toLong()
                    } finally {
                        // 풀 커넥션이므로 세션 설정을 되돌린다. role 은 NOLOGIN 이고 소유 객체가 없어 남겨 둔다
                        statement.execute("RESET ROLE")
                        statement.execute("RESET search_path")
                        statement.execute("DROP SCHEMA IF EXISTS $schema CASCADE")
                    }
                }
            },
        )!!

        // then
        result.first shouldBe "v55_owner"
        result.second shouldBe 1L
    }

    private fun Statement.queryString(sql: String): String = executeQuery(sql).use { resultSet ->
        resultSet.next()
        resultSet.getString(1)
    }
}
