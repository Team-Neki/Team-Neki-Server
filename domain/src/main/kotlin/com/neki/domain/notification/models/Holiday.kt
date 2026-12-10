package com.neki.domain.notification.models

import java.time.LocalDate

/**
 * fileName       : Holiday
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 공휴일과 알림 발송 기준일(notifyDate = date + notifyOffsetDays)
 */
data class Holiday(val date: LocalDate, val name: String, val notifyOffsetDays: Int) {
    val notifyDate: LocalDate
        get() = date.plusDays(notifyOffsetDays.toLong())
}
