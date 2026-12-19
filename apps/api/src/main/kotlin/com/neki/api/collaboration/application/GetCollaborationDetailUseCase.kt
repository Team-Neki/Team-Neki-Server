package com.neki.api.collaboration.application

import com.neki.api.collaboration.api.dto.CollaborationResponse
import com.neki.core.annotation.UseCase
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.core.properties.AppProperties
import java.time.LocalDateTime

/**
 * fileName       : GetCollaborationDetailUseCase
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:55
 * description    : 콜라보 상세(PDP) 조회. 지금은 mock 데이터를 반환한다
 */
@UseCase
class GetCollaborationDetailUseCase(private val appProperties: AppProperties) {
    fun execute(collaborationId: Long): CollaborationResponse.GetCollaboration {
        val item: CollaborationMockData.Item = CollaborationMockData.findById(collaborationId)
            ?: throw BusinessException(ResultCode.NOT_FOUND)
        val now: LocalDateTime = LocalDateTime.now()

        return CollaborationResponse.GetCollaboration(
            collaborationId = item.id,
            collaborationImages = item.imageUrls(appProperties.server.url).map {
                CollaborationResponse.GetCollaboration.Image(it)
            },
            collaborationName = item.name,
            brandId = item.brandId,
            brandImageUrl = item.brandImageUrl(appProperties.server.url),
            brandName = item.brandName,
            status = item.status(now),
            startDate = item.startDate,
            endDate = item.endDate,
            isNew = item.isNew(now),
            description = item.description,
            sourceUrl = item.sourceUrl,
            sourceType = item.sourceType,
        )
    }
}
