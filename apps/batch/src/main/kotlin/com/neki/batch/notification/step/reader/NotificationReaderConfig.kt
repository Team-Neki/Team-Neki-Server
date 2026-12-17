package com.neki.batch.notification.step.reader

import com.neki.batch.notification.job.NotificationJobConfig
import com.neki.domain.notification.models.Holiday
import com.neki.domain.notification.repository.HolidayRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.batch.core.configuration.annotation.StepScope
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.LocalDate

/**
 * fileName       : NotificationReaderConfig
 * author         : darren
 * date           : 2026. 12. 15.
 * description    : 정기 알림 step 3개의 reader 빈. 세 reader 는 NotificationItemReader 하나에 대상 조회 방식
 *   (NotificationTargetFinder 의 weekly/weekend/holidayPage)만 바꿔 끼운다.
 *   businessDate 잡 파라미터를 받는 @StepScope 빈이라 실행마다 새로 만들어진다.
 *   businessDate 누락·형식 오류는 첫 read() 때 이 빈 생성에서 예외가 나 step FAILED -> job FAILED -> 종료 코드 0 이 아님이다.
 */
@Configuration
class NotificationReaderConfig {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    @Bean(WEEKLY_READER)
    @StepScope
    fun weeklyReader(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        targetFinder: NotificationTargetFinder,
    ): NotificationItemReader {
        val date: LocalDate = NotificationJobConfig.parseBusinessDate(businessDate)
        return NotificationItemReader(
            pageSize = PAGE_SIZE,
            source = { afterUserId: Long, limit: Int ->
                targetFinder.weeklyPage(date, afterUserId, limit)
            },
        )
    }

    @Bean(WEEKEND_READER)
    @StepScope
    fun weekendReader(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        targetFinder: NotificationTargetFinder,
    ): NotificationItemReader {
        // 대상 조회에는 날짜가 필요 없지만 누락·형식 오류를 다른 Job 과 같이 실패로 만든다
        NotificationJobConfig.parseBusinessDate(businessDate)
        return NotificationItemReader(
            pageSize = PAGE_SIZE,
            source = { afterUserId: Long, limit: Int ->
                targetFinder.weekendPage(afterUserId, limit)
            },
        )
    }

    /** 발송일(notifyDate)에 해당하는 공휴일이 없으면 0건으로 COMPLETED 다 */
    @Bean(HOLIDAY_READER)
    @StepScope
    fun holidayReader(
        @Value("#{jobParameters['${NotificationJobConfig.PARAM_BUSINESS_DATE}']}") businessDate: String?,
        targetFinder: NotificationTargetFinder,
        holidayRepository: HolidayRepository,
    ): NotificationItemReader {
        val date: LocalDate = NotificationJobConfig.parseBusinessDate(businessDate)
        val holiday: Holiday? = holidayRepository.findByNotifyDate(date)
        if (holiday == null) {
            log.info("businessDate {} 는 공휴일 알림 발송일이 아닙니다. 발송 없이 끝냅니다", date)
            return NotificationItemReader.empty()
        }
        val holidayName: String = holiday.name
        return NotificationItemReader(
            pageSize = PAGE_SIZE,
            source = { afterUserId: Long, limit: Int ->
                targetFinder.holidayPage(date, holidayName, afterUserId, limit)
            },
        )
    }

    companion object {
        /** 동의자 keyset 페이지 크기. PhotoClient 의 IN 파라미터 수 상한이기도 하다 */
        const val PAGE_SIZE = 100

        const val WEEKLY_READER = "weeklyReader"
        const val WEEKEND_READER = "weekendReader"
        const val HOLIDAY_READER = "holidayReader"
    }
}
