package com.neki.domain.notification.models

/**
 * fileName       : MessageVariable
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 알림 문구 개인화 변수. token 은 템플릿의 {token} 치환 자리 표시자다.
 */
enum class MessageVariable(val token: String) {
    RECENT_UPLOAD_DAY("최근 업로드 요일"),
    HOLIDAY_NAME("공휴일명"),
}
