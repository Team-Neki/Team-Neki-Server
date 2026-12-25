package com.neki.domain.collaboration.models

/**
 * fileName       : CollaborationFilter
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 목록 필터. 비어 있는 조건은 거르지 않는다
 */
data class CollaborationFilter(
    val brandIds: Set<Long> = emptySet(),
    val statuses: Set<CollaborationStatus> = emptySet(),
    val excludeIds: Set<Long> = emptySet(),
)
