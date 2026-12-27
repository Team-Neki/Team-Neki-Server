package com.neki.domain.notification.models

import com.neki.core.domain.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.LocalDate

/**
 * fileName       : Holiday
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 공휴일과 알림 발송 기준일(notifyDate = date + notifyOffsetDays). TB_HOLIDAY(V56).
 *   연간 갱신은 V56 주석 참고.
 *   원본(Team-Neki-Notification holidays.csv + InMemoryHolidayRepository) 대비 차이:
 *   - 같은 날짜 중복: 원본은 나중 값으로 덮어썼다 -> UNIQUE(uq_holiday_holiday_date)로 거부한다.
 *   - notifyOffsetDays 범위: 원본은 제한 없이 ±2 초과 WARN 만 남겼다 -> CHECK(ck_holiday_notify_offset_days) -7 ~ 7.
 *     CHECK 는 엔티티에 선언하지 않는다(DB 제약이 기준).
 */
@Entity
@Table(
    name = "TB_HOLIDAY",
    uniqueConstraints = [
        UniqueConstraint(name = "uq_holiday_holiday_date", columnNames = ["holiday_date"]),
    ],
)
class Holiday(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "holiday_date", nullable = false)
    val date: LocalDate,

    @Column(name = "name", nullable = false, length = 64)
    val name: String,

    @Column(name = "notify_offset_days", nullable = false)
    val notifyOffsetDays: Int = 0,
) : BaseTimeEntity() {

    /** 알림 발송 기준일. backing field 가 없어 매핑되지 않는다 */
    val notifyDate: LocalDate
        get() = date.plusDays(notifyOffsetDays.toLong())
}
