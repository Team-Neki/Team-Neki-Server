package com.neki.domain.collaboration.models

import java.time.LocalDate

/**
 * fileName       : CollaborationCondition
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 조회 조건. brandIds 는 노출 브랜드로 좁힌 값이라 비어 있지 않고,
 *   statuses, excludeIds 는 비어 있으면 거르지 않는다. today 는 상태·신규 여부를 정하는 오늘(KST)
 */
data class CollaborationCondition(
    val brandIds: Collection<Long>,
    val statuses: Collection<CollaborationStatus>,
    val excludeIds: Collection<Long>,
    val today: LocalDate,
)
