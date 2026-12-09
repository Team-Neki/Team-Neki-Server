package com.neki.domain.notification.models

/**
 * fileName       : SendTarget
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 알림 발송 대상 사용자와 FCM 토큰, 문구 변수값
 */
data class SendTarget(
    val userId: Long,
    val fcmToken: String,
    val variables: Map<MessageVariable, String?> = emptyMap(),
)
