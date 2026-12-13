package com.neki.api.collaboration.application

import com.neki.api.collaboration.api.dto.CollaborationRequest
import com.neki.api.collaboration.api.dto.CollaborationResponse
import com.neki.core.annotation.UseCase
import java.time.LocalDateTime

/**
 * fileName       : GetCollaborationFilterUseCase
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:54
 * description    : 콜라보 목록 필터 조회. 지금은 mock 데이터를 반환한다
 */
@UseCase
class GetCollaborationFilterUseCase {
    fun execute(filterGroup: CollaborationRequest.FilterGroup): CollaborationResponse.GetFilter {
        val brandIds: Set<Long> = CollaborationMockData.brandIds(filterGroup)
        val brandFilter: List<CollaborationResponse.GetFilter.BrandFilter> =
            CollaborationMockData.filterWithoutBrand(filterGroup, LocalDateTime.now())
                .filter { brandIds.isEmpty() || it.brandId in brandIds }
                .groupBy { it.brandId }
                .toSortedMap()
                .map { (brandId, items) ->
                    CollaborationResponse.GetFilter.BrandFilter(
                        id = brandId,
                        name = items.first().brandName,
                        count = items.size,
                    )
                }

        return CollaborationResponse.GetFilter(
            brandFilter = brandFilter,
            statusFilter = CollaborationResponse.StatusType.entries.map {
                CollaborationResponse.GetFilter.StatusFilter(it)
            },
        )
    }
}
