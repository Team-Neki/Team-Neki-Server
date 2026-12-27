package com.neki.domain.notification

import com.neki.domain.notification.models.MessageTone
import com.neki.domain.notification.models.MessageVariable
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.RenderedMessage
import com.neki.domain.notification.models.fallbackTone

/**
 * fileName       : MessageRenderer
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 알림 종류와 톤으로 문구 템플릿(9종)을 고르고 변수를 치환한다.
 *   필수 변수값이 없거나 공백이면 알림 종류의 fallbackTone 템플릿으로 폴백한다.
 */
object MessageRenderer {

    private data class Template(val title: String, val body: String, val requiredVariable: MessageVariable? = null)

    private fun templateFor(type: NotificationType, tone: MessageTone): Template = when (type) {
        NotificationType.WEEKLY_REMINDER -> when (tone) {
            MessageTone.INFORMATIVE -> Template(
                title = "일주일 전 사진이 있어요",
                body = "네키에 저장한 네컷을 다시 확인해보세요.",
            )
            MessageTone.FRIENDLY -> Template(
                title = "벌써 일주일 전 네컷이에요",
                body = "지난 사진을 네키에서 다시 꺼내보세요.",
            )
            MessageTone.SUGGESTIVE -> Template(
                title = "{최근 업로드 요일}처럼 오늘도 남겨볼까요?",
                body = "오늘 찍은 사진도 네키에 정리해보세요.",
                requiredVariable = MessageVariable.RECENT_UPLOAD_DAY,
            )
        }

        NotificationType.WEEKEND_EXPLORE -> when (tone) {
            MessageTone.INFORMATIVE -> Template(
                title = "주말 전 포토부스 확인하기",
                body = "가까운 포토부스를 네키 지도에서 확인해보세요.",
            )
            MessageTone.FRIENDLY -> Template(
                title = "이번 주말엔 어디서 찍을까요?",
                body = "약속 전에 근처 포토부스를 미리 찾아보세요.",
            )
            MessageTone.SUGGESTIVE -> Template(
                title = "약속 전에 미리 찾아보세요",
                body = "가까운 포토부스를 네키 지도에서 확인해보세요.",
            )
        }

        NotificationType.HOLIDAY_EXPLORE -> when (tone) {
            MessageTone.INFORMATIVE -> Template(
                title = "{공휴일명} 포토부스 확인하기",
                body = "쉬는 날 방문할 포토부스를 네키 지도에서 확인해보세요.",
                requiredVariable = MessageVariable.HOLIDAY_NAME,
            )
            MessageTone.FRIENDLY -> Template(
                title = "{공휴일명}에 약속 있으신가요?",
                body = "약속 전에 근처 포토부스를 미리 확인해보세요!",
                requiredVariable = MessageVariable.HOLIDAY_NAME,
            )
            MessageTone.SUGGESTIVE -> Template(
                title = "쉬는 날 가기 좋은 포토부스",
                body = "네키 지도에서 가까운 포토부스를 확인해보세요.",
            )
        }
    }

    fun render(
        type: NotificationType,
        assignedTone: MessageTone,
        variables: Map<MessageVariable, String?>,
    ): RenderedMessage {
        val template: Template = templateFor(type, assignedTone)
        val required = template.requiredVariable

        if (required == null) {
            return RenderedMessage(
                title = template.title,
                body = template.body,
                actualTone = assignedTone,
                variableApplied = false,
            )
        }

        val value: String? = variables[required]

        if (!value.isNullOrBlank()) {
            return RenderedMessage(
                title = template.title.replace("{${required.token}}", value),
                body = template.body.replace("{${required.token}}", value),
                actualTone = assignedTone,
                variableApplied = true,
            )
        }

        val fallback = type.fallbackTone
        val fallbackTemplate: Template = templateFor(type, fallback)
        return RenderedMessage(
            title = fallbackTemplate.title,
            body = fallbackTemplate.body,
            actualTone = fallback,
            variableApplied = false,
        )
    }
}
