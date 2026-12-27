package com.neki.batch.notification.job

import com.neki.domain.notification.repository.HolidayRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.batch.core.JobExecution
import org.springframework.batch.core.JobExecutionListener
import org.springframework.stereotype.Component
import java.time.LocalDate

/**
 * fileName       : HolidayCoverageCheckListener
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : holidayExploreJob 시작 시 TB_HOLIDAY 의 마지막 공휴일이 businessDate + 60일 이내면 연간 갱신 누락 WARN 을 남긴다.
 *   공휴일이 시드되지 않은 날은 holidayExploreJob 이 조용히 0건으로 끝나므로 이 WARN 이 유일한 신호다.
 *   Job 은 멈추지 않는다. businessDate 파라미터가 없거나 형식이 틀리면 아무것도 하지 않는다(실패 처리는 step 이 한다).
 */
@Component
class HolidayCoverageCheckListener(private val holidayRepository: HolidayRepository) : JobExecutionListener {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    override fun beforeJob(jobExecution: JobExecution) {
        val raw: String = jobExecution.jobParameters.getString(NotificationJobConfig.PARAM_BUSINESS_DATE) ?: return
        val businessDate: LocalDate = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return
        val latest: LocalDate? = holidayRepository.findLatestHolidayDate()
        if (isRunningOut(latest, businessDate)) {
            log.warn(
                "TB_HOLIDAY 마지막 공휴일 {} 가 businessDate {} + {}일 이내입니다. " +
                    "다음 해 공휴일을 새 마이그레이션 V<n>__add_<year>_holidays.sql 로 추가하세요 (V56 주석)",
                latest ?: "없음",
                businessDate,
                RENEWAL_WARN_DAYS,
            )
        }
    }

    /** 마지막 공휴일이 없거나 businessDate + 60일 이후가 아니면 true */
    fun isRunningOut(businessDate: LocalDate): Boolean =
        isRunningOut(holidayRepository.findLatestHolidayDate(), businessDate)

    private fun isRunningOut(latest: LocalDate?, businessDate: LocalDate): Boolean =
        latest == null || !latest.isAfter(businessDate.plusDays(RENEWAL_WARN_DAYS))

    companion object {
        const val RENEWAL_WARN_DAYS: Long = 60L
    }
}
