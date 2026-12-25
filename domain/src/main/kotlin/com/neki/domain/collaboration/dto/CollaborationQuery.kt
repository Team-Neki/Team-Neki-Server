package com.neki.domain.collaboration.dto

import com.neki.core.domain.vo.Pagination
import com.neki.domain.collaboration.models.CollaborationFilter

/**
 * fileName       : CollaborationQuery
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Collaboration domain query. userId 는 브랜드를 지도와 같은 순서로 받는 데 쓴다
 */
object CollaborationQuery {
    data class GetCollaborations(val userId: Long, val filter: CollaborationFilter, val pagination: Pagination)

    data class GetFilter(val userId: Long, val filter: CollaborationFilter)

    data class GetBanners(val userId: Long)

    data class GetCollaboration(val userId: Long, val collaborationId: Long)
}
