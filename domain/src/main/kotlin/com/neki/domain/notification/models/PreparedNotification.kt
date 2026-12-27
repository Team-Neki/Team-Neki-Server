package com.neki.domain.notification.models

import java.time.LocalDate

/**
 * fileName       : PreparedNotification
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 발송 판정이 끝나 전송 대기 중인 알림
 */
data class PreparedNotification(
    val target: SendTarget,
    val type: NotificationType,
    val message: RenderedMessage,
    val businessDate: LocalDate,
)
