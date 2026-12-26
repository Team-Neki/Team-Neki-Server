package com.neki.batch.notification.job

import com.neki.batch.notification.step.NotificationStepConfig
import org.springframework.batch.core.Job
import org.springframework.batch.core.Step
import org.springframework.batch.core.job.builder.JobBuilder
import org.springframework.batch.core.repository.JobRepository
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.LocalDate

/**
 * fileName       : NotificationJobConfig
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 정기 알림 Job 3개. 각 Job 은 청크 step 하나다(NotificationStepConfig).
 *   Prefect 가 --spring.batch.job.name 으로 하나를 고르고 Asia/Seoul 기준 businessDate 를 넘긴다(⑥).
 *   원본 Team-Neki-Notification 의 cron 3개와 1:1 이다.
 *
 *   incrementer 는 run.id 만 이월하는 RunIdOnlyIncrementer 다(이유는 그 KDoc). 재실행은 항상 새 JobInstance 로 처음부터
 *   돌고, 멱등은 notification_log 의 exists 판정과 UNIQUE(user_id, notification_type, business_date)가 보장한다.
 *   businessDate 누락·형식 오류는 첫 read() 때 step-scoped 빈 생성에서 실패한다. 기동 실패 대신 Job FAILED -> 종료 코드
 *   계약으로 일원화하려고 DefaultJobParametersValidator 를 쓰지 않는다. PUSH_NOT_CONFIGURED 도 step FAILED -> job FAILED
 *   -> 종료 코드 0 이 아님이다.
 *   원본 NotificationJobLauncher(launchedAt 파라미터, 실행 중 가드)는 이 incrementer 와 Prefect concurrency_limit=1(⑥)로 대체한다.
 */
@Configuration
class NotificationJobConfig {

    @Bean(WEEKLY_REMINDER_JOB)
    fun weeklyReminderJob(
        jobRepository: JobRepository,
        @Qualifier(NotificationStepConfig.WEEKLY_STEP) weeklyStep: Step,
    ): Job = JobBuilder(WEEKLY_REMINDER_JOB, jobRepository)
        .incrementer(RunIdOnlyIncrementer())
        .start(weeklyStep)
        .build()

    @Bean(WEEKEND_EXPLORE_JOB)
    fun weekendExploreJob(
        jobRepository: JobRepository,
        @Qualifier(NotificationStepConfig.WEEKEND_STEP) weekendStep: Step,
    ): Job = JobBuilder(WEEKEND_EXPLORE_JOB, jobRepository)
        .incrementer(RunIdOnlyIncrementer())
        .start(weekendStep)
        .build()

    @Bean(HOLIDAY_EXPLORE_JOB)
    fun holidayExploreJob(
        jobRepository: JobRepository,
        @Qualifier(NotificationStepConfig.HOLIDAY_STEP) holidayStep: Step,
        holidayCoverageCheckListener: HolidayCoverageCheckListener,
    ): Job = JobBuilder(HOLIDAY_EXPLORE_JOB, jobRepository)
        .incrementer(RunIdOnlyIncrementer())
        .listener(holidayCoverageCheckListener)
        .start(holidayStep)
        .build()

    companion object {
        const val WEEKLY_REMINDER_JOB = "weeklyReminderJob"
        const val WEEKEND_EXPLORE_JOB = "weekendExploreJob"
        const val HOLIDAY_EXPLORE_JOB = "holidayExploreJob"

        /** Prefect 가 넘기는 잡 파라미터. 발송 기준일 (businessDate=2026-06-18) */
        const val PARAM_BUSINESS_DATE = "businessDate"

        /** 누락이면 오늘로 대체하지 않고 실패한다(원본은 KST 오늘로 대체) */
        fun parseBusinessDate(raw: String?): LocalDate {
            val value: String = requireNotNull(raw) { "businessDate 파라미터가 없습니다 (예: businessDate=2026-06-18)" }
            return LocalDate.parse(value)
        }
    }
}
