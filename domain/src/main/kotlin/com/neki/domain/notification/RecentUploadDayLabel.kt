package com.neki.domain.notification

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * fileName       : RecentUploadDayLabel
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : {최근 업로드 요일} 변수값("지난 X요일"). 요일 이름은 JDK 로케일에 기대지 않고 명시 맵으로 둔다.
 *   원본: Team-Neki-Notification apps/batch/src/main/kotlin/com/neki/notification/batch/adapter/out/read/KoreanWeekday.kt
 */
object RecentUploadDayLabel {

    private val LABEL: Map<DayOfWeek, String> = mapOf(
        DayOfWeek.MONDAY to "월요일",
        DayOfWeek.TUESDAY to "화요일",
        DayOfWeek.WEDNESDAY to "수요일",
        DayOfWeek.THURSDAY to "목요일",
        DayOfWeek.FRIDAY to "금요일",
        DayOfWeek.SATURDAY to "토요일",
        DayOfWeek.SUNDAY to "일요일",
    )

    fun of(uploadedOn: LocalDate): String = "지난 ${LABEL.getValue(uploadedOn.dayOfWeek)}"
}
