package com.neki.domain.collaboration.dto

import com.neki.core.domain.vo.Pagination
import com.neki.domain.collaboration.models.CollaborationFilter
import com.neki.domain.collaboration.models.CollaborationStatus

/**
 * fileName       : CollaborationQuery
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Collaboration domain query.
 */
object CollaborationQuery {
    data class GetCollaborations(val filter: CollaborationFilter, val pagination: Pagination)

    /** userId 는 브랜드 칩을 사용자의 지도 브랜드 필터와 같은 순서로 놓는 데 쓴다 */
    data class GetFilter(val userId: Long, val filter: CollaborationFilter)

    data class GetCollaboration(val collaborationId: Long)

    /** 관리자 목록. 숨긴 콜라보도 포함하며 null 인 조건은 걸지 않는다 */
    data class GetAllCollaborations(
        val brandId: Long?,
        val hidden: Boolean?,
        val status: CollaborationStatus?,
        val keyword: String?,
        val pagination: Pagination,
    )
}
