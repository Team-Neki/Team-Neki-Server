package com.neki.batch.notification.step

import com.neki.batch.notification.step.processor.NotificationItemProcessor
import com.neki.batch.notification.step.processor.NotificationProcessorConfig
import com.neki.batch.notification.step.reader.NotificationReaderConfig
import com.neki.batch.notification.step.reader.SendTargetPagingReader
import com.neki.batch.notification.step.writer.NotificationItemWriter
import com.neki.domain.notification.models.PreparedNotification
import com.neki.domain.notification.models.SendTarget
import org.springframework.batch.core.Step
import org.springframework.batch.core.repository.JobRepository
import org.springframework.batch.core.step.builder.StepBuilder
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager

/**
 * fileName       : NotificationStepConfig
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 정기 알림 청크 step 3개를 조립한다. reader(동의자 keyset 페이지 -> photo 필터) -> processor(중복 판정, 렌더링)
 *   -> writer(발송, notification_log, hist). 세 step 은 리더와 NotificationType 만 다르다.
 *   reader 빈은 reader/NotificationReaderConfig, processor 빈은 processor/NotificationProcessorConfig,
 *   writer 는 writer/NotificationItemWriter 에 있다.
 *   faultTolerant(skip/retry)는 두지 않는다. 한 건의 예외가 step 을 멈추고, 재실행은 중복 방지 키로 이어서 돈다.
 *   원본: Team-Neki-Notification NotificationStepFactory.kt 와 WeeklyReminderJob/WeekendExploreJob/HolidayExploreJob
 */
@Configuration
class NotificationStepConfig(
    private val jobRepository: JobRepository,
    private val transactionManager: PlatformTransactionManager,
) {

    @Bean(WEEKLY_STEP)
    fun weeklyStep(
        @Qualifier(NotificationReaderConfig.WEEKLY_READER) reader: SendTargetPagingReader,
        @Qualifier(NotificationProcessorConfig.WEEKLY_PROCESSOR) processor: NotificationItemProcessor,
        writer: NotificationItemWriter,
    ): Step = StepBuilder(WEEKLY_STEP, jobRepository)
        .chunk<SendTarget, PreparedNotification>(CHUNK_SIZE, transactionManager)
        .reader(reader)
        .processor(processor)
        .writer(writer)
        .build()

    @Bean(WEEKEND_STEP)
    fun weekendStep(
        @Qualifier(NotificationReaderConfig.WEEKEND_READER) reader: SendTargetPagingReader,
        @Qualifier(NotificationProcessorConfig.WEEKEND_PROCESSOR) processor: NotificationItemProcessor,
        writer: NotificationItemWriter,
    ): Step = StepBuilder(WEEKEND_STEP, jobRepository)
        .chunk<SendTarget, PreparedNotification>(CHUNK_SIZE, transactionManager)
        .reader(reader)
        .processor(processor)
        .writer(writer)
        .build()

    @Bean(HOLIDAY_STEP)
    fun holidayStep(
        @Qualifier(NotificationReaderConfig.HOLIDAY_READER) reader: SendTargetPagingReader,
        @Qualifier(NotificationProcessorConfig.HOLIDAY_PROCESSOR) processor: NotificationItemProcessor,
        writer: NotificationItemWriter,
    ): Step = StepBuilder(HOLIDAY_STEP, jobRepository)
        .chunk<SendTarget, PreparedNotification>(CHUNK_SIZE, transactionManager)
        .reader(reader)
        .processor(processor)
        .writer(writer)
        .build()

    companion object {
        /** 원본과 같다. 건별 트랜잭션이라 중복 창(발송 후 log 커밋 전 실패)이 1건으로 줄어든다 */
        const val CHUNK_SIZE = 1

        const val WEEKLY_STEP = "weeklyStep"
        const val WEEKEND_STEP = "weekendStep"
        const val HOLIDAY_STEP = "holidayStep"
    }
}
