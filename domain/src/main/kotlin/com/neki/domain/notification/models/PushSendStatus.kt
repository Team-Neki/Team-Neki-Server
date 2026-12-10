package com.neki.domain.notification.models

/**
 * fileName       : PushSendStatus
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 푸시 발송 결과 상태. 원본 FcmResult 를 ArchUnit Result 접미사 규칙 때문에 이름만 바꿨다.
 *   상수 이름은 notification_log.fcm_result 저장값이므로 변경 금지.
 */
enum class PushSendStatus {
    SUCCESS,
    FAILED,
    SKIPPED,
}
