package com.neki.batch.notification.job

import com.neki.domain.notification.external.PushNotificationSender
import com.neki.domain.notification.infra.persist.jpa.JpaHolidayRepository
import com.neki.domain.notification.infra.persist.jpa.JpaNotificationHistRepository
import com.neki.domain.notification.infra.persist.jpa.JpaNotificationLogRepository
import com.neki.domain.notification.infra.persist.jpa.JpaNotificationRepository
import com.neki.domain.notification.models.Holiday
import com.neki.domain.notification.models.Notification
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.batch.core.BatchStatus
import org.springframework.batch.core.Job
import org.springframework.batch.core.JobExecution
import org.springframework.batch.core.JobParameters
import org.springframework.batch.core.JobParametersBuilder
import org.springframework.batch.core.explore.JobExplorer
import org.springframework.batch.core.launch.JobLauncher
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import java.time.LocalDate
import java.util.Collections

/**
 * fileName       : NotificationJobTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 정기 알림 Job 3개를 H2 에서 끝까지 돌린다. FCM 은 토큰을 기록하는 RecordingPushSender 로 대체한다.
 *                  픽스처와 기대 문구는 원본 Team-Neki-Notification apps/batch/src/test/kotlin/com/neki/notification/batch/
 *                  NotificationJobE2ETest.kt 와 같다. businessDate 2026-06-18(목)은 epochDay 20622 가 3 의 배수라
 *                  톤이 userId % 3 과 같다. 발송 전용 sender 빈 때문에 다른 batch 테스트와 컨텍스트를 공유하지 않도록
 *                  DB 이름을 따로 둔다
 */
@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:notification-job;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
    ],
)
@ActiveProfiles("test")
@Import(NotificationJobTest.RecordingSenderConfig::class)
class NotificationJobTest {

    @TestConfiguration
    class RecordingSenderConfig {
        @Bean
        @Primary
        fun recordingPushSender(): RecordingPushSender = RecordingPushSender()
    }

    class RecordingPushSender : PushNotificationSender {
        val sentTokens: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override fun send(token: String, title: String, body: String, link: String?): String {
            sentTokens.add(token)
            return "message-id"
        }
    }

    @Autowired
    private lateinit var jobLauncher: JobLauncher

    @Autowired
    private lateinit var jobExplorer: JobExplorer

    @Autowired
    @Qualifier(NotificationJobConfig.WEEKLY_REMINDER_JOB)
    private lateinit var weeklyReminderJob: Job

    @Autowired
    @Qualifier(NotificationJobConfig.WEEKEND_EXPLORE_JOB)
    private lateinit var weekendExploreJob: Job

    @Autowired
    @Qualifier(NotificationJobConfig.HOLIDAY_EXPLORE_JOB)
    private lateinit var holidayExploreJob: Job

    @Autowired
    private lateinit var recordingPushSender: RecordingPushSender

    @Autowired
    private lateinit var notificationRepository: JpaNotificationRepository

    @Autowired
    private lateinit var holidayRepository: JpaHolidayRepository

    @Autowired
    private lateinit var notificationLogRepository: JpaNotificationLogRepository

    @Autowired
    private lateinit var notificationHistRepository: JpaNotificationHistRepository

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    @BeforeEach
    fun setUp() {
        // 원본 픽스처: user2 만 미동의
        listOf(1L to true, 2L to false, 3L to true, 4L to true, 5L to true).forEach { (userId: Long, agreed: Boolean) ->
            notificationRepository.save(Notification(userId = userId, deviceToken = "tok-$userId", pushAgreed = agreed))
        }
        givenPhoto(1L, "2026-06-11 10:00:00")
        givenPhoto(1L, "2026-06-17 09:00:00")
        givenPhoto(2L, "2026-06-11 10:00:00")
        givenPhoto(4L, "2026-05-29 12:00:00")
        givenPhoto(5L, "2026-06-11 10:00:00")
    }

    @AfterEach
    fun tearDown() {
        notificationLogRepository.deleteAllInBatch()
        notificationHistRepository.deleteAllInBatch()
        jdbcTemplate.update("delete from TB_PHOTO_IMAGE")
        notificationRepository.deleteAllInBatch()
        holidayRepository.deleteAllInBatch()
        recordingPushSender.sentTokens.clear()
    }

    @Test
    @DisplayName("weekend 는 동의자 전원에게 보내고 log, hist 를 남긴다")
    fun weekendSendsToAllAgreed() {
        // when
        val execution: JobExecution = launch(weekendExploreJob)

        // then
        execution.status shouldBe BatchStatus.COMPLETED
        logUserIds("WEEKEND_EXPLORE") shouldContainExactly listOf(1L, 3L, 4L, 5L)
        jdbcTemplate.queryForObject(
            "select count(*) from notification_log where fcm_result = 'SUCCESS'",
            Int::class.java,
        ) shouldBe 4
        histUserIds("WEEKEND_EXPLORE") shouldContainExactly listOf(1L, 3L, 4L, 5L)
        recordingPushSender.sentTokens.size shouldBe 4
    }

    @Test
    @DisplayName("weekend 를 같은 businessDate 로 다시 돌리면 중복 발송하지 않는다")
    fun weekendRerunIsDeduplicated() {
        // given
        launch(weekendExploreJob).status shouldBe BatchStatus.COMPLETED
        recordingPushSender.sentTokens.clear()

        // when
        val second: JobExecution = launch(weekendExploreJob)

        // then
        second.status shouldBe BatchStatus.COMPLETED
        recordingPushSender.sentTokens.shouldBeEmpty()
        notificationLogRepository.count() shouldBe 4L
        notificationHistRepository.count() shouldBe 4L
    }

    @Test
    @DisplayName("weekly 는 7일 전 업로드 동의자에게 '지난 X요일' 로 치환한 문구를 보낸다")
    fun weeklySendsToUploadersWithLabel() {
        // when
        val execution: JobExecution = launch(weeklyReminderJob)

        // then: 06-11 업로드 + 동의 = user1, user5. user5 는 톤 2(SUGGESTIVE, 변수 필요)
        execution.status shouldBe BatchStatus.COMPLETED
        logUserIds("WEEKLY_REMINDER") shouldContainExactly listOf(1L, 5L)
        val row: Map<String, Any?> = jdbcTemplate.queryForMap(
            "select title, variable_applied from notification_log where user_id = 5 and notification_type = 'WEEKLY_REMINDER'",
        )
        row["title"] shouldBe "지난 목요일처럼 오늘도 남겨볼까요?"
        row["variable_applied"] shouldBe true
        histUserIds("WEEKLY_REMINDER") shouldContainExactly listOf(1L, 5L)
        jdbcTemplate.queryForObject(
            "select title from TB_NOTIFICATION_HIST where user_id = 5 and type = 'WEEKLY_REMINDER'",
            String::class.java,
        ) shouldBe "지난 목요일처럼 오늘도 남겨볼까요?"
    }

    @Test
    @DisplayName("weekly 는 soft delete 된 사진을 업로드로 세지 않는다")
    fun weeklyIgnoresSoftDeletedPhotos() {
        // given
        jdbcTemplate.update(
            "update TB_PHOTO_IMAGE set deleted_at = ? where user_id = 1 and created_at = ?",
            "2026-06-12 00:00:00",
            "2026-06-11 10:00:00",
        )

        // when
        val execution: JobExecution = launch(weeklyReminderJob)

        // then
        execution.status shouldBe BatchStatus.COMPLETED
        logUserIds("WEEKLY_REMINDER") shouldContainExactly listOf(5L)
    }

    @Test
    @DisplayName("원시 페이지 100명이 전부 걸러져도 다음 페이지의 대상에게 보낸다")
    fun weeklyContinuesAfterFullyFilteredPage() {
        // given: 1001..1100 은 사진 없음(첫 페이지 100명 전부 걸러짐), 1101 만 06-11 업로드
        tearDown()
        (1001L..1101L).forEach { userId: Long ->
            notificationRepository.save(Notification(userId = userId, deviceToken = "tok-$userId", pushAgreed = true))
        }
        givenPhoto(1101L, "2026-06-11 10:00:00")

        // when
        val execution: JobExecution = launch(weeklyReminderJob)

        // then
        execution.status shouldBe BatchStatus.COMPLETED
        logUserIds("WEEKLY_REMINDER") shouldContainExactly listOf(1101L)
    }

    @Test
    @DisplayName("holiday 는 발송일이 아니면 아무것도 보내지 않고 COMPLETED 다")
    fun holidayNoopOnNonNotifyDate() {
        // when
        val execution: JobExecution = launch(holidayExploreJob)

        // then
        execution.status shouldBe BatchStatus.COMPLETED
        recordingPushSender.sentTokens.shouldBeEmpty()
        notificationLogRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("holiday 는 발송일이면 최근 1개월 업로드 동의자에게 공휴일명으로 치환한 문구를 보낸다")
    fun holidaySendsOnNotifyDate() {
        // given
        val holiday: Holiday = holidayRepository.save(
            Holiday(date = LocalDate.of(2026, 6, 18), name = "테스트공휴일", notifyOffsetDays = 0),
        )
        holiday.name shouldBe "테스트공휴일"
        holiday.notifyDate shouldBe LocalDate.of(2026, 6, 18)

        // when
        val execution: JobExecution = launch(holidayExploreJob)

        // then: 최근 1개월 업로드 + 동의 = user1, user4, user5. user1 은 톤 1(FRIENDLY, 변수 필요)
        execution.status shouldBe BatchStatus.COMPLETED
        logUserIds("HOLIDAY_EXPLORE") shouldContainExactly listOf(1L, 4L, 5L)
        jdbcTemplate.queryForObject(
            "select title from notification_log where user_id = 1 and notification_type = 'HOLIDAY_EXPLORE'",
            String::class.java,
        ) shouldBe "테스트공휴일에 약속 있으신가요?"
    }

    @Test
    @DisplayName("holiday 는 notify_offset_days -1 이면 공휴일 전날에 보낸다")
    fun holidaySendsDayBeforeWithMinusOneOffset() {
        // given
        holidayRepository.save(Holiday(date = LocalDate.of(2026, 6, 19), name = "테스트공휴일", notifyOffsetDays = -1))

        // when
        val execution: JobExecution = launch(holidayExploreJob)

        // then
        execution.status shouldBe BatchStatus.COMPLETED
        logUserIds("HOLIDAY_EXPLORE") shouldContainExactly listOf(1L, 4L, 5L)
    }

    @Test
    @DisplayName("직전 실행의 businessDate 를 이월하지 않아 businessDate 없이 다시 돌리면 FAILED 이고 보내지 않는다")
    fun missingBusinessDateIsNotInherited() {
        // given
        launch(weekendExploreJob).status shouldBe BatchStatus.COMPLETED
        notificationLogRepository.deleteAllInBatch()
        notificationHistRepository.deleteAllInBatch()
        recordingPushSender.sentTokens.clear()

        // when: 기동 시 JobLauncherApplicationRunner 와 같이 incrementer 결과만 쓰고 businessDate 는 넘기지 않는다
        val params: JobParameters = JobParametersBuilder(jobExplorer).getNextJobParameters(weekendExploreJob)
            .toJobParameters()
        val execution: JobExecution = jobLauncher.run(weekendExploreJob, params)

        // then
        params.getString(NotificationJobConfig.PARAM_BUSINESS_DATE).shouldBeNull()
        execution.status shouldBe BatchStatus.FAILED
        notificationLogRepository.count() shouldBe 0L
        recordingPushSender.sentTokens.shouldBeEmpty()
    }

    /** 기동 시 JobLauncherApplicationRunner 가 하는 것과 같은 파라미터 구성 (incrementer 적용 뒤 인자 병합) */
    private fun launch(job: Job, businessDate: String = BUSINESS_DATE): JobExecution {
        val params: JobParameters = JobParametersBuilder(jobExplorer)
            .getNextJobParameters(job)
            .addString(NotificationJobConfig.PARAM_BUSINESS_DATE, businessDate)
            .toJobParameters()
        return jobLauncher.run(job, params)
    }

    /** created_at 을 직접 넣으려고 JPA Auditing 을 거치지 않고 SQL 로 넣는다 */
    private fun givenPhoto(userId: Long, createdAt: String) {
        jdbcTemplate.update(
            "insert into TB_PHOTO_IMAGE (user_id, media_id, created_at, updated_at) values (?, ?, ?, ?)",
            userId,
            userId,
            createdAt,
            createdAt,
        )
    }

    private fun logUserIds(type: String): List<Long> = jdbcTemplate.queryForList(
        "select user_id from notification_log where notification_type = ? order by user_id",
        Long::class.java,
        type,
    )

    private fun histUserIds(type: String): List<Long> = jdbcTemplate.queryForList(
        "select user_id from TB_NOTIFICATION_HIST where type = ? order by user_id",
        Long::class.java,
        type,
    )

    companion object {
        // 목요일. epochDay 20622 는 3 의 배수
        private const val BUSINESS_DATE = "2026-06-18"
    }
}
