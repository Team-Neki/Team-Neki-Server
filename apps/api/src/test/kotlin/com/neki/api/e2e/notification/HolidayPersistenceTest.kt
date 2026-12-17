package com.neki.api.e2e.notification

import com.neki.api.e2e.E2ETestBase
import com.neki.domain.notification.infra.persist.jpa.JpaHolidayRepository
import com.neki.domain.notification.models.Holiday
import com.neki.domain.notification.repository.HolidayRepository
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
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
import java.sql.Date
import java.time.LocalDate
import java.util.UUID

/**
 * fileName       : HolidayPersistenceTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : V56 TB_HOLIDAY 스키마 계약(UNIQUE, CHECK), 시드, HolidayRepository.findByNotifyDate/findLatestHolidayDate 조회 규칙 검증
 *   (Testcontainers + Flyway). E2ETestBase 가 매 테스트 전에 public 테이블을 비우므로 V56 시드는
 *   임시 스키마에서 V56 전체를 다시 실행해 검증한다.
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT) // 다른 E2E 와 컨텍스트를 공유한다
class HolidayPersistenceTest : E2ETestBase() {

    @Autowired
    private lateinit var holidayRepository: HolidayRepository

    @Autowired
    private lateinit var jpaHolidayRepository: JpaHolidayRepository

    private fun save(date: LocalDate, name: String = "공휴일", offset: Int = 0): Holiday =
        jpaHolidayRepository.saveAndFlush(Holiday(date = date, name = name, notifyOffsetDays = offset))

    private fun insertRaw(date: LocalDate, offset: Int) {
        jdbcTemplate.update(
            "INSERT INTO TB_HOLIDAY (holiday_date, name, notify_offset_days) VALUES (?, ?, ?)",
            Date.valueOf(date),
            "공휴일",
            offset,
        )
    }

    private fun v56Sql(): String = ClassPathResource("db/migration/V56__create_holiday_table.sql")
        .getContentAsString(StandardCharsets.UTF_8)

    @Test
    @DisplayName("저장하면 컬럼이 그대로 저장되고 created_at, updated_at 이 채워진다")
    fun givenHoliday_whenSave_thenRawColumnsStored() {
        // given
        val holiday: Holiday = Holiday(date = LocalDate.of(2026, 12, 25), name = "성탄절", notifyOffsetDays = -1)

        // when
        val saved: Holiday = jpaHolidayRepository.saveAndFlush(holiday)

        // then
        val row: Map<String, Any?> = jdbcTemplate.queryForMap("SELECT * FROM TB_HOLIDAY WHERE id = ?", saved.id)
        row["name"] shouldBe "성탄절"
        row["notify_offset_days"] shouldBe -1
        row["created_at"].shouldNotBeNull()
        row["updated_at"].shouldNotBeNull()
        jdbcTemplate.queryForObject(
            "SELECT holiday_date FROM TB_HOLIDAY WHERE id = ?",
            LocalDate::class.java,
            saved.id,
        ) shouldBe LocalDate.of(2026, 12, 25)
    }

    @Test
    @DisplayName("같은 holiday_date 를 두 번 저장하면 unique 위반이다")
    fun givenSameDateTwice_whenSave_thenViolation() {
        // given
        save(LocalDate.of(2026, 10, 9), name = "한글날")

        // when & then
        assertThrows<DataIntegrityViolationException> {
            save(LocalDate.of(2026, 10, 9), name = "한글날", offset = -1)
        }
    }

    @Test
    @DisplayName("notify_offset_days 는 -7 ~ 7 만 허용한다")
    fun givenOffsetBoundary_whenInsert_thenCheckApplied() {
        // when & then
        shouldNotThrowAny { insertRaw(LocalDate.of(2026, 1, 1), 7) }
        shouldNotThrowAny { insertRaw(LocalDate.of(2026, 1, 2), -7) }
        assertThrows<DataIntegrityViolationException> { insertRaw(LocalDate.of(2026, 1, 3), 8) }
        assertThrows<DataIntegrityViolationException> { insertRaw(LocalDate.of(2026, 1, 4), -8) }
    }

    @Test
    @DisplayName("offset 0 이면 공휴일 당일에 조회되고 다음 날에는 조회되지 않는다")
    fun givenZeroOffset_whenFindByNotifyDate_thenSameDayOnly() {
        // given
        save(LocalDate.of(2026, 10, 9), name = "한글날")

        // when & then
        holidayRepository.findByNotifyDate(LocalDate.of(2026, 10, 9))!!.name shouldBe "한글날"
        holidayRepository.findByNotifyDate(LocalDate.of(2026, 10, 10)).shouldBeNull()
    }

    @Test
    @DisplayName("offset -1 이면 전날에 조회되고 공휴일 당일에는 조회되지 않는다")
    fun givenMinusOneOffset_whenFindByNotifyDate_thenDayBeforeOnly() {
        // given
        save(LocalDate.of(2026, 12, 25), name = "성탄절", offset = -1)

        // when & then
        val found: Holiday? = holidayRepository.findByNotifyDate(LocalDate.of(2026, 12, 24))
        found.shouldNotBeNull()
        found.date shouldBe LocalDate.of(2026, 12, 25)
        found.name shouldBe "성탄절"
        holidayRepository.findByNotifyDate(LocalDate.of(2026, 12, 25)).shouldBeNull()
    }

    @Test
    @DisplayName("발송일에 해당하는 공휴일이 없으면 null 이다")
    fun givenNoMatchingHoliday_whenFindByNotifyDate_thenNull() {
        // given
        save(LocalDate.of(2026, 10, 9), name = "한글날")

        // when & then
        holidayRepository.findByNotifyDate(LocalDate.of(2026, 11, 11)).shouldBeNull()
    }

    @Test
    @DisplayName("±7 후보 중 notifyDate 가 같은 행만 고르고, 다른 후보가 먼저 저장돼 있어도 무시한다")
    fun givenMultipleCandidates_whenFindByNotifyDate_thenMatchingRowOnly() {
        // given
        // 둘 다 02-07 의 ±7 후보다. 02-08(offset -2) 은 02-06 발송, 02-07(offset 0) 은 02-07 발송이다
        save(LocalDate.of(2027, 2, 8), name = "설날 셋째날", offset = -2)
        save(LocalDate.of(2027, 2, 7), name = "설날 둘째날", offset = 0)

        // when
        val found: Holiday? = holidayRepository.findByNotifyDate(LocalDate.of(2027, 2, 7))

        // then
        found.shouldNotBeNull()
        found.date shouldBe LocalDate.of(2027, 2, 7)
        found.name shouldBe "설날 둘째날"
    }

    @Test
    @DisplayName("같은 발송일에 공휴일이 겹치면 holiday_date 가 이른 행을 고른다")
    fun givenOverlappingNotifyDate_whenFindByNotifyDate_thenEarliestHolidayDate() {
        // given
        // 02-08(offset -1) 과 02-07(offset 0) 의 발송일이 모두 02-07 이다. 저장 순서는 02-08 이 먼저다
        save(LocalDate.of(2027, 2, 8), name = "설날 셋째날", offset = -1)
        save(LocalDate.of(2027, 2, 7), name = "설날 둘째날", offset = 0)

        // when
        val found: Holiday? = holidayRepository.findByNotifyDate(LocalDate.of(2027, 2, 7))

        // then
        found.shouldNotBeNull()
        found.date shouldBe LocalDate.of(2027, 2, 7)
    }

    @Test
    @DisplayName("offset 이 ±2 를 넘어도 -7 ~ 7 안이면 조회되고, ±7 경계도 조회된다")
    fun givenLargeOffsets_whenFindByNotifyDate_thenMatched() {
        // given
        save(LocalDate.of(2026, 9, 24), name = "추석", offset = 5)
        save(LocalDate.of(2026, 3, 1), name = "삼일절", offset = -7)
        save(LocalDate.of(2026, 5, 5), name = "어린이날", offset = 7)

        // when & then
        holidayRepository.findByNotifyDate(LocalDate.of(2026, 9, 29))!!.name shouldBe "추석"
        holidayRepository.findByNotifyDate(LocalDate.of(2026, 2, 22))!!.name shouldBe "삼일절"
        holidayRepository.findByNotifyDate(LocalDate.of(2026, 5, 12))!!.name shouldBe "어린이날"
    }

    @Test
    @DisplayName("행이 없으면 findLatestHolidayDate 는 null 이다")
    fun givenNoHoliday_whenFindLatestHolidayDate_thenNull() {
        // when & then
        holidayRepository.findLatestHolidayDate().shouldBeNull()
    }

    @Test
    @DisplayName("findLatestHolidayDate 는 저장 순서와 무관하게 가장 늦은 holiday_date 다")
    fun givenHolidays_whenFindLatestHolidayDate_thenLatestDate() {
        // given
        save(LocalDate.of(2026, 12, 25), name = "성탄절")
        save(LocalDate.of(2027, 5, 13), name = "부처님오신날")
        save(LocalDate.of(2027, 1, 1), name = "신정")

        // when & then
        holidayRepository.findLatestHolidayDate() shouldBe LocalDate.of(2027, 5, 13)
    }

    @Test
    @DisplayName("V56 를 빈 스키마에서 실행하면 원본 holidays.csv 18행이 offset 0 으로 시드된다")
    fun givenEmptySchema_whenRunV56_thenSeeded() {
        // given
        // public 의 시드는 E2ETestBase 가 매 테스트 전에 비우므로 임시 스키마에서 V56 전체를 다시 실행한다
        val schema: String = "v56_test_" + UUID.randomUUID().toString().replace("-", "")
        val v56: String = v56Sql()
        val expectedDates: List<LocalDate> = listOf(
            "2026-07-17", "2026-08-15", "2026-08-17", "2026-09-24", "2026-09-25", "2026-09-26",
            "2026-10-03", "2026-10-05", "2026-10-09", "2026-12-25",
            "2027-01-01", "2027-02-06", "2027-02-07", "2027-02-08", "2027-03-01", "2027-05-01",
            "2027-05-05", "2027-05-13",
        ).map(LocalDate::parse)

        // when
        val rows: List<Triple<LocalDate, String, Int>> = jdbcTemplate.execute(
            ConnectionCallback { connection ->
                connection.createStatement().use { statement ->
                    try {
                        statement.execute("CREATE SCHEMA $schema")
                        statement.execute("SET search_path TO $schema")
                        statement.execute(v56)
                        statement.executeQuery(
                            "SELECT holiday_date, name, notify_offset_days FROM $schema.tb_holiday ORDER BY id",
                        ).use { resultSet ->
                            buildList {
                                while (resultSet.next()) {
                                    add(
                                        Triple(
                                            resultSet.getObject("holiday_date", LocalDate::class.java),
                                            resultSet.getString("name"),
                                            resultSet.getInt("notify_offset_days"),
                                        ),
                                    )
                                }
                            }
                        }
                    } finally {
                        // 풀 커넥션이므로 세션 설정을 되돌린다
                        statement.execute("RESET search_path")
                        statement.execute("DROP SCHEMA IF EXISTS $schema CASCADE")
                    }
                }
            },
        )!!

        // then
        rows.size shouldBe 18
        rows.map { row: Triple<LocalDate, String, Int> -> row.first } shouldBe expectedDates
        rows.all { row: Triple<LocalDate, String, Int> -> row.third == 0 } shouldBe true
        rows.first { row: Triple<LocalDate, String, Int> -> row.first == LocalDate.of(2026, 8, 17) }
            .second shouldBe "광복절"
        rows.first { row: Triple<LocalDate, String, Int> -> row.first == LocalDate.of(2026, 10, 5) }
            .second shouldBe "개천절"
    }
}
