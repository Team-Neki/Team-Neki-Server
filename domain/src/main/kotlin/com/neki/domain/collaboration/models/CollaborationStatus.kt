package com.neki.domain.collaboration.models

/**
 * fileName       : CollaborationStatus
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 진행 상태. 저장하지 않고 조회할 때 운영 기간과 오늘(KST)로 정한다
 */
enum class CollaborationStatus {
    ONGOING,
    UPCOMING,
    END,
}
