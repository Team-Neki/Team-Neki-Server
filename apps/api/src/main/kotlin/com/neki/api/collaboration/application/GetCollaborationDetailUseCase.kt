package com.neki.api.collaboration.application

import com.neki.api.collaboration.application.dto.CollaborationAssembler
import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.annotation.UseCase
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationImage
import com.neki.domain.collaboration.service.CollaborationService

/**
 * fileName       : GetCollaborationDetailUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 상세 조회. 종료된 콜라보도 볼 수 있다
 */
@UseCase
class GetCollaborationDetailUseCase(
    private val collaborationService: CollaborationService,
    private val mapClient: MapClient,
    private val transactionRunner: TransactionRunner,
) {
    fun execute(query: CollaborationQuery.GetCollaboration): CollaborationResult.GetCollaboration {
        val (collaboration: Collaboration, images: List<CollaborationImage>) = transactionRunner.readOnly {
            val found: Collaboration = collaborationService.getCollaboration(query)
            found to collaborationService.getImages(found)
        }

        // 목록에서 빠지는 브랜드(지도 미노출)의 콜라보는 상세도 없는 것으로 본다
        val brand: CollaborationBrand =
            mapClient.findOrderedBrands(query.userId).find { it.id == collaboration.brandId }
                ?: throw BusinessException(ResultCode.NOT_FOUND)

        return CollaborationAssembler.toDetail(collaboration, images, brand, Collaboration.today())
    }
}
