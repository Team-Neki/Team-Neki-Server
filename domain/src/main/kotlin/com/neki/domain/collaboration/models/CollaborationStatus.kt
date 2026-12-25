package com.neki.domain.collaboration.models

/**
 * fileName       : CollaborationStatus
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 진행 상태. 저장하지 않고 날짜와 오늘(KST)로 계산한다
 */
enum class CollaborationStatus {
    ONGOING,
    UPCOMING,
    END,
}
