package com.neki.domain.notification.models

/**
 * fileName       : RenderedMessage
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 렌더링된 알림 문구. actualTone 은 폴백이 일어나면 배정 톤과 다를 수 있다.
 */
data class RenderedMessage(
    val title: String,
    val body: String,
    val actualTone: MessageTone,
    val variableApplied: Boolean,
)
