package com.neki.domain.notification.infra.persist

import com.neki.domain.notification.infra.persist.jpa.JpaHolidayRepository
import com.neki.domain.notification.models.Holiday
import com.neki.domain.notification.repository.HolidayRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Repository
import java.time.LocalDate
import kotlin.math.abs

/**
 * fileName       : HolidayRepositoryAdapter
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 발송일 기준 공휴일 조회. notify_offset_days 는 CHECK 로 -7 ~ 7 이므로 holiday_date 가
 *   date ± 7 안인 행만 후보로 읽고 notifyDate 를 메모리에서 비교한다.
 *   원본(Team-Neki-Notification InMemoryHolidayRepository) 대비 차이:
 *   - 같은 발송일에 여러 공휴일이 겹치면 WARN 을 남긴다(원본에는 없음). 첫 행 선택은 holiday_date, id 오름차순(원본은 CSV 적재 순서).
 *   - ±2 초과 오프셋 WARN 은 원본(조회마다 전체 행)과 달리 ±7 후보에 대해서만 남는다.
 */
@Repository
class HolidayRepositoryAdapter(private val jpaRepository: JpaHolidayRepository) : HolidayRepository {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    override fun findByNotifyDate(date: LocalDate): Holiday? {
        val candidates: List<Holiday> = jpaRepository.findAllByDateBetweenOrderByDateAscIdAsc(
            date.minusDays(MAX_OFFSET_DAYS),
            date.plusDays(MAX_OFFSET_DAYS),
        )
        candidates
            .filter { holiday: Holiday -> abs(holiday.notifyOffsetDays.toLong()) > WARN_OFFSET_DAYS }
            .forEach { holiday: Holiday ->
                log.warn(
                    "공휴일 '{}'({}) 의 notify_offset_days {} 가 ±{} 를 넘습니다. 의도한 값인지 확인하세요",
                    holiday.name,
                    holiday.date,
                    holiday.notifyOffsetDays,
                    WARN_OFFSET_DAYS,
                )
            }

        val matched: List<Holiday> = candidates.filter { holiday: Holiday -> holiday.notifyDate == date }
        if (matched.size > 1) {
            val first: Holiday = matched.first()
            log.warn(
                "발송일 {} 에 공휴일 {}건이 겹칩니다. 첫 행 '{}'({})만 사용합니다",
                date,
                matched.size,
                first.name,
                first.date,
            )
        }
        return matched.firstOrNull()
    }

    override fun findLatestHolidayDate(): LocalDate? = jpaRepository.findFirstByOrderByDateDesc()?.date

    companion object {
        /** V56 ck_holiday_notify_offset_days 와 같아야 한다 */
        private const val MAX_OFFSET_DAYS: Long = 7L
        private const val WARN_OFFSET_DAYS: Long = 2L
    }
}
