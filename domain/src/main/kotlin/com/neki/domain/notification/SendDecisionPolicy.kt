package com.neki.domain.notification

import com.neki.domain.notification.models.MessageTone
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.RenderedMessage
import com.neki.domain.notification.models.SendDecision
import com.neki.domain.notification.models.SendTarget
import com.neki.domain.notification.models.SkipReason
import java.time.LocalDate

/**
 * fileName       : SendDecisionPolicy
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 대상별 발송 판정. 중복 발송이면 스킵하고, 아니면 톤 배정 후 문구를 렌더링해 발송으로 판정한다.
 *   원본: Team-Neki-Notification domain/service/NotificationProcessor.kt
 */
object SendDecisionPolicy {

    fun decide(
        target: SendTarget,
        type: NotificationType,
        alreadySent: Boolean,
        businessDate: LocalDate,
    ): SendDecision {
        // 동의 필터는 읽기 쿼리(WHERE push_agreed = true)가 담당한다. 여기서는 중복 발송만 판정한다.
        if (alreadySent) {
            return SendDecision.Skip(SkipReason.ALREADY_SENT)
        }
        val tone: MessageTone = ToneAssignmentPolicy.assign(target.userId, businessDate)
        val message: RenderedMessage = MessageRenderer.render(type, tone, target.variables)
        return SendDecision.Send(message)
    }
}
