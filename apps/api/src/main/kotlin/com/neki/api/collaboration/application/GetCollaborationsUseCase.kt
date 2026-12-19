package com.neki.api.collaboration.application

import com.neki.api.collaboration.api.dto.CollaborationRequest
import com.neki.api.collaboration.api.dto.CollaborationResponse
import com.neki.core.annotation.UseCase
import com.neki.core.properties.AppProperties
import java.time.LocalDateTime

/**
 * fileName       : GetCollaborationsUseCase
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:54
 * description    : 콜라보 목록(PLP) 조회. 지금은 mock 데이터를 반환한다
 */
@UseCase
class GetCollaborationsUseCase(private val appProperties: AppProperties) {
    fun execute(
        filterGroup: CollaborationRequest.FilterGroup,
        page: Int,
        size: Int,
    ): CollaborationResponse.GetCollaborations {
        val now: LocalDateTime = LocalDateTime.now()
        val filtered: List<CollaborationMockData.Item> = CollaborationMockData.filter(filterGroup, now)

        val from: Int = page.toLong().times(size).coerceAtMost(filtered.size.toLong()).toInt()
        val to: Int = minOf(from + size, filtered.size)

        return CollaborationResponse.GetCollaborations(
            collaborations = filtered.subList(from, to).map {
                CollaborationResponse.GetCollaborations.Collaboration(
                    collaborationId = it.id,
                    collaborationImageUrl = it.imageUrls(appProperties.server.url).first(),
                    collaborationName = it.name,
                    brandId = it.brandId,
                    brandName = it.brandName,
                    brandImageUrl = it.brandImageUrl(appProperties.server.url),
                    status = it.status(now),
                    startDate = it.startDate,
                    endDate = it.endDate,
                    isNew = it.isNew(now),
                )
            },
            hasNext = to < filtered.size,
        )
    }
}
