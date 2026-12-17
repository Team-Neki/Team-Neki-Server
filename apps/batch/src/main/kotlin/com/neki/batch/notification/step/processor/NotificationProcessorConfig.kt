package com.neki.batch.notification.step.processor

import com.neki.batch.notification.application.NotificationSendService
import com.neki.batch.notification.job.NotificationJobConfig
import com.neki.domain.notification.models.NotificationType
import org.springframework.batch.core.configuration.annotation.StepScope
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * fileName       : NotificationProcessorConfig
 * author         : darren
 * date           : 2026. 12. 15.
 * description    : 정기 알림 step 3개의 processor 빈. 세 processor 는 NotificationType 만 다르다.
 *   businessDate 잡 파라미터를 받는 @StepScope 빈이라 실행마다 새로 만들어진다.
 */
@Configuration
class NotificationProcessorConfig {

    @Bean(WEEKLY_PROCESSOR)
    @StepScope
    fun weeklyProcessor(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        sendService: NotificationSendService,
    ): NotificationItemProcessor = NotificationItemProcessor(
        NotificationType.WEEKLY_REMINDER,
        NotificationJobConfig.parseBusinessDate(businessDate),
        sendService,
    )

    @Bean(WEEKEND_PROCESSOR)
    @StepScope
    fun weekendProcessor(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        sendService: NotificationSendService,
    ): NotificationItemProcessor = NotificationItemProcessor(
        NotificationType.WEEKEND_EXPLORE,
        NotificationJobConfig.parseBusinessDate(businessDate),
        sendService,
    )

    @Bean(HOLIDAY_PROCESSOR)
    @StepScope
    fun holidayProcessor(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        sendService: NotificationSendService,
    ): NotificationItemProcessor = NotificationItemProcessor(
        NotificationType.HOLIDAY_EXPLORE,
        NotificationJobConfig.parseBusinessDate(businessDate),
        sendService,
    )

    companion object {
        const val WEEKLY_PROCESSOR = "weeklyProcessor"
        const val WEEKEND_PROCESSOR = "weekendProcessor"
        const val HOLIDAY_PROCESSOR = "holidayProcessor"
    }
}
