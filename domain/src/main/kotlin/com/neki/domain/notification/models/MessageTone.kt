package com.neki.domain.notification.models

/**
 * fileName       : MessageTone
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 알림 문구 톤. 선언 순서가 곧 톤 인덱스(0, 1, 2)이며 ToneAssignmentPolicy 가 entries 를 인덱스로 참조하므로 순서 변경 금지.
 *   상수 이름은 notification_log.message_tone 저장값이므로 변경 금지.
 */
enum class MessageTone {
    INFORMATIVE,
    FRIENDLY,
    SUGGESTIVE,
}
