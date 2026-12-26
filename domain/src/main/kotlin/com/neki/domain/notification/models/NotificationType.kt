package com.neki.domain.notification.models

/**
 * fileName       : NotificationType
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 정기 푸시 알림 종류. 상수 이름은 notification_log.notification_type 저장값이므로 변경 금지.
 *   fallbackTone 은 필수 변수가 없을 때 대신 쓰는 변수 없는 문구의 톤이다.
 */
enum class NotificationType {
    WEEKLY_REMINDER,
    WEEKEND_EXPLORE,
    HOLIDAY_EXPLORE,
}

val NotificationType.fallbackTone: MessageTone
    get() = when (this) {
        NotificationType.WEEKLY_REMINDER -> MessageTone.INFORMATIVE
        NotificationType.WEEKEND_EXPLORE -> MessageTone.INFORMATIVE
        NotificationType.HOLIDAY_EXPLORE -> MessageTone.SUGGESTIVE
    }
