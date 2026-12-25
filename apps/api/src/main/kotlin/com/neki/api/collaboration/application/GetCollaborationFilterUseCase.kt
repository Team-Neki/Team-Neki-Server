package com.neki.api.collaboration.application

import com.neki.api.collaboration.application.dto.CollaborationAssembler
import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.annotation.UseCase
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationCount
import com.neki.domain.collaboration.service.CollaborationService

/**
 * fileName       : GetCollaborationFilterUseCase
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:54
 * description    : 콜라보 목록 필터 조회. filterGroup 을 전부 적용한 현재 목록 안에서 칩마다 센다.
 *                  0건인 칩도 내려준다
 */
@UseCase
class GetCollaborationFilterUseCase(
    private val collaborationService: CollaborationService,
    private val mapClient: MapClient,
) {

    fun execute(query: CollaborationQuery.GetFilter): CollaborationResult.GetFilter {
        val brands: List<CollaborationBrand> = mapClient.findBrands(query.userId)
        val counts: List<CollaborationCount> = collaborationService.countCollaborations(query, brands.map { it.id })

        return CollaborationAssembler.toFilter(brands, counts)
    }
}
