package com.neki.domain.notification.models

/**
 * fileName       : SendDecision
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 대상별 알림 발송 판정 결과(발송 또는 스킵)와 스킵 사유
 */
sealed interface SendDecision {
    data class Send(val message: RenderedMessage) : SendDecision

    data class Skip(val reason: SkipReason) : SendDecision
}

enum class SkipReason {
    // 동의 필터는 읽기 쿼리(WHERE push_agreed = true)가 단일 출처로 담당한다.
    ALREADY_SENT,
}
