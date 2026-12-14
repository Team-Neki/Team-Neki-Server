package com.neki.batch.notification.step

import com.neki.batch.notification.application.NotificationSendService
import com.neki.batch.notification.job.NotificationJobConfig
import com.neki.batch.notification.reader.NotificationTargetReader
import com.neki.batch.notification.reader.SendTargetPagingReader
import com.neki.domain.notification.models.Holiday
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.PreparedNotification
import com.neki.domain.notification.models.SendTarget
import com.neki.domain.notification.repository.HolidayRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.batch.core.Step
import org.springframework.batch.core.configuration.annotation.StepScope
import org.springframework.batch.core.repository.JobRepository
import org.springframework.batch.core.step.builder.StepBuilder
import org.springframework.batch.item.Chunk
import org.springframework.batch.item.ItemProcessor
import org.springframework.batch.item.ItemReader
import org.springframework.batch.item.ItemWriter
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager
import java.time.LocalDate

/**
 * fileName       : NotificationStepConfig
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 정기 알림 청크 step 3개. reader(동의자 keyset 페이지 -> photo 필터) -> processor(중복 판정, 렌더링)
 *   -> writer(발송, notification_log, hist). 세 step 은 리더와 NotificationType 만 다르다.
 *   reader/processor 는 businessDate 잡 파라미터를 받는 @StepScope 빈이라 실행마다 새로 만들어진다.
 *   businessDate 누락·형식 오류는 첫 read() 때 이 빈 생성에서 예외가 나 step FAILED -> job FAILED -> 종료 코드 0 이 아님이다.
 *   faultTolerant(skip/retry)는 두지 않는다. 한 건의 예외가 step 을 멈추고, 재실행은 중복 방지 키로 이어서 돈다.
 *   원본: Team-Neki-Notification NotificationStepFactory.kt 와 WeeklyReminderJob/WeekendExploreJob/HolidayExploreJob
 */
@Configuration
class NotificationStepConfig(
    private val jobRepository: JobRepository,
    private val transactionManager: PlatformTransactionManager,
) {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    @Bean(WEEKLY_STEP)
    fun weeklyStep(
        @Qualifier(WEEKLY_READER) reader: SendTargetPagingReader,
        @Qualifier(WEEKLY_PROCESSOR) processor: NotificationItemProcessor,
        writer: ItemWriter<PreparedNotification>,
    ): Step = chunkStep(WEEKLY_STEP, reader, processor, writer)

    @Bean(WEEKEND_STEP)
    fun weekendStep(
        @Qualifier(WEEKEND_READER) reader: SendTargetPagingReader,
        @Qualifier(WEEKEND_PROCESSOR) processor: NotificationItemProcessor,
        writer: ItemWriter<PreparedNotification>,
    ): Step = chunkStep(WEEKEND_STEP, reader, processor, writer)

    @Bean(HOLIDAY_STEP)
    fun holidayStep(
        @Qualifier(HOLIDAY_READER) reader: SendTargetPagingReader,
        @Qualifier(HOLIDAY_PROCESSOR) processor: NotificationItemProcessor,
        writer: ItemWriter<PreparedNotification>,
    ): Step = chunkStep(HOLIDAY_STEP, reader, processor, writer)

    @Bean(WEEKLY_READER)
    @StepScope
    fun weeklyReader(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        targetReader: NotificationTargetReader,
    ): SendTargetPagingReader {
        val date: LocalDate = NotificationJobConfig.parseBusinessDate(businessDate)
        return SendTargetPagingReader(PAGE_SIZE) { afterUserId: Long, limit: Int ->
            targetReader.weeklyPage(date, afterUserId, limit)
        }
    }

    @Bean(WEEKEND_READER)
    @StepScope
    fun weekendReader(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        targetReader: NotificationTargetReader,
    ): SendTargetPagingReader {
        // 대상 조회에는 날짜가 필요 없지만 누락·형식 오류를 다른 Job 과 같이 실패로 만든다
        NotificationJobConfig.parseBusinessDate(businessDate)
        return SendTargetPagingReader(PAGE_SIZE) { afterUserId: Long, limit: Int ->
            targetReader.weekendPage(afterUserId, limit)
        }
    }

    /** 발송일(notifyDate)에 해당하는 공휴일이 없으면 0건으로 COMPLETED 다 */
    @Bean(HOLIDAY_READER)
    @StepScope
    fun holidayReader(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        targetReader: NotificationTargetReader,
        holidayRepository: HolidayRepository,
    ): SendTargetPagingReader {
        val date: LocalDate = NotificationJobConfig.parseBusinessDate(businessDate)
        val holiday: Holiday? = holidayRepository.findByNotifyDate(date)
        if (holiday == null) {
            log.info("businessDate {} 는 공휴일 알림 발송일이 아닙니다. 발송 없이 끝냅니다", date)
            return SendTargetPagingReader.empty()
        }
        val holidayName: String = holiday.name
        return SendTargetPagingReader(PAGE_SIZE) { afterUserId: Long, limit: Int ->
            targetReader.holidayPage(date, holidayName, afterUserId, limit)
        }
    }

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

    /** 무상태라 세 step 이 공유한다. 건마다 발송하고 notification_log, hist 를 남긴다 */
    @Bean(WRITER)
    fun notificationItemWriter(sendService: NotificationSendService): ItemWriter<PreparedNotification> =
        ItemWriter<PreparedNotification> { chunk: Chunk<out PreparedNotification> ->
            chunk.forEach { prepared: PreparedNotification -> sendService.dispatch(prepared) }
        }

    private fun chunkStep(
        name: String,
        reader: ItemReader<SendTarget>,
        processor: ItemProcessor<SendTarget, PreparedNotification>,
        writer: ItemWriter<PreparedNotification>,
    ): Step = StepBuilder(name, jobRepository)
        .chunk<SendTarget, PreparedNotification>(CHUNK_SIZE, transactionManager)
        .reader(reader)
        .processor(processor)
        .writer(writer)
        .build()

    companion object {
        /** 원본과 같다. 건별 트랜잭션이라 중복 창(발송 후 log 커밋 전 실패)이 1건으로 줄어든다 */
        const val CHUNK_SIZE = 1

        /** 동의자 keyset 페이지 크기. PhotoClient 의 IN 파라미터 수 상한이기도 하다 */
        const val PAGE_SIZE = 100

        const val WEEKLY_STEP = "weeklyStep"
        const val WEEKEND_STEP = "weekendStep"
        const val HOLIDAY_STEP = "holidayStep"

        const val WEEKLY_READER = "weeklyReader"
        const val WEEKEND_READER = "weekendReader"
        const val HOLIDAY_READER = "holidayReader"

        const val WEEKLY_PROCESSOR = "weeklyProcessor"
        const val WEEKEND_PROCESSOR = "weekendProcessor"
        const val HOLIDAY_PROCESSOR = "holidayProcessor"

        const val WRITER = "notificationItemWriter"
    }
}
