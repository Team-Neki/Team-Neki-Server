package com.neki.api.collaboration.application

import com.neki.api.collaboration.application.dto.CollaborationAssembler
import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.annotation.UseCase
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.service.CollaborationService

/**
 * fileName       : GetCollaborationDetailUseCase
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:55
 * description    : 콜라보 상세(PDP) 조회. 숨김이거나 노출하지 않는 브랜드의 콜라보면 NOT_FOUND
 */
@UseCase
class GetCollaborationDetailUseCase(
    private val collaborationService: CollaborationService,
    private val mapClient: MapClient,
) {

    fun execute(query: CollaborationQuery.GetCollaboration): CollaborationResult.Collaboration {
        val brands: Map<Long, CollaborationBrand> = mapClient.findBrands(query.userId).associateBy { it.id }
        val collaboration: Collaboration = collaborationService.getCollaboration(query, brands.keys)

        return CollaborationAssembler.toCollaboration(collaboration, brands.getValue(collaboration.brandId))
    }
}
