package com.neki.domain.notification.repository

import com.neki.domain.notification.models.Holiday
import java.time.LocalDate

/**
 * fileName       : HolidayRepository
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 공휴일 조회 포트 (TB_HOLIDAY)
 */
interface HolidayRepository {

    /** notifyDate(= holiday_date + notify_offset_days) 가 date 인 공휴일. 둘 이상이면 holiday_date, id 오름차순 첫 행 */
    fun findByNotifyDate(date: LocalDate): Holiday?

    /** 가장 늦은 holiday_date. 행이 없으면 null. 연간 갱신 누락 감지용 */
    fun findLatestHolidayDate(): LocalDate?
}
