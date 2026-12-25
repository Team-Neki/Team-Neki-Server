package com.neki.domain.collaboration.dto

import com.neki.core.domain.vo.Pagination
import com.neki.domain.collaboration.models.CollaborationStatus

/**
 * fileName       : CollaborationQuery
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Collaboration domain query
 */
object CollaborationQuery {

    /**
     * 필터끼리는 AND, 한 필터 안의 값끼리는 OR. 빈 목록이면 그 필터를 걸지 않는다
     */
    data class Filter(
        val brandIds: List<Long> = emptyList(),
        val statuses: List<CollaborationStatus> = emptyList(),
        val excludeIds: List<Long> = emptyList(),
    )

    data class GetCollaborations(val userId: Long, val filter: Filter, val pagination: Pagination)

    data class GetFilter(val userId: Long, val filter: Filter)

    data class GetCollaboration(val userId: Long, val collaborationId: Long)
}
