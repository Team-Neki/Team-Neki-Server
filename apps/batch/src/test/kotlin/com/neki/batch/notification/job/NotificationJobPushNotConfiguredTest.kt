package com.neki.batch.notification.job

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.notification.infra.persist.jpa.JpaNotificationHistRepository
import com.neki.domain.notification.infra.persist.jpa.JpaNotificationLogRepository
import com.neki.domain.notification.infra.persist.jpa.JpaNotificationRepository
import com.neki.domain.notification.models.Notification
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.batch.core.BatchStatus
import org.springframework.batch.core.Job
import org.springframework.batch.core.JobExecution
import org.springframework.batch.core.JobParameters
import org.springframework.batch.core.JobParametersBuilder
import org.springframework.batch.core.StepExecution
import org.springframework.batch.core.explore.JobExplorer
import org.springframework.batch.core.launch.JobLauncher
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

/**
 * fileName       : NotificationJobPushNotConfiguredTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : test 프로필은 Firebase 키 위치를 없는 리소스로 두어(키 미마운트 상황) 실제 FcmPushNotificationAdapter 가 PUSH_NOT_CONFIGURED 를 던진다.
 *                  발송 대상이 있으면 첫 건에서 Job FAILED 이고 notification_log, hist 를 남기지 않는지 확인한다.
 *                  설정은 SearchIndexJobTest 와 같아 컨텍스트 캐시를 공유한다
 */
@SpringBootTest
@ActiveProfiles("test")
class NotificationJobPushNotConfiguredTest {

    @Autowired
    private lateinit var jobLauncher: JobLauncher

    @Autowired
    private lateinit var jobExplorer: JobExplorer

    @Autowired
    @Qualifier(NotificationJobConfig.WEEKEND_EXPLORE_JOB)
    private lateinit var weekendExploreJob: Job

    @Autowired
    private lateinit var notificationRepository: JpaNotificationRepository

    @Autowired
    private lateinit var notificationLogRepository: JpaNotificationLogRepository

    @Autowired
    private lateinit var notificationHistRepository: JpaNotificationHistRepository

    @AfterEach
    fun tearDown() {
        notificationLogRepository.deleteAllInBatch()
        notificationHistRepository.deleteAllInBatch()
        notificationRepository.deleteAllInBatch()
    }

    @Test
    @DisplayName("FCM 미설정이면 첫 건에서 Job FAILED 이고 log, hist 를 남기지 않는다")
    fun pushNotConfiguredFailsJob() {
        // given
        listOf(1L, 2L).forEach { userId: Long ->
            notificationRepository.save(Notification(userId = userId, deviceToken = "tok-$userId", pushAgreed = true))
        }
        val params: JobParameters = JobParametersBuilder(jobExplorer)
            .getNextJobParameters(weekendExploreJob)
            .addString(NotificationJobConfig.PARAM_BUSINESS_DATE, "2026-06-18")
            .toJobParameters()

        // when
        val execution: JobExecution = jobLauncher.run(weekendExploreJob, params)

        // then
        execution.status shouldBe BatchStatus.FAILED
        val step: StepExecution = execution.stepExecutions.single()
        step.writeCount shouldBe 0L
        step.rollbackCount.toInt() shouldBeGreaterThanOrEqual 1
        notificationLogRepository.count() shouldBe 0L
        notificationHistRepository.count() shouldBe 0L
        val cause: BusinessException? = execution.allFailureExceptions
            .flatMap { failure: Throwable -> generateSequence(failure) { it.cause }.toList() }
            .filterIsInstance<BusinessException>()
            .firstOrNull()
        cause.shouldNotBeNull()
        cause.resultCode shouldBe ResultCode.PUSH_NOT_CONFIGURED
    }
}
