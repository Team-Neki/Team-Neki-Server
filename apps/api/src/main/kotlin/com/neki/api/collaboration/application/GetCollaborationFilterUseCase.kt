package com.neki.api.collaboration.application

import com.neki.api.collaboration.api.dto.CollaborationRequest
import com.neki.api.collaboration.api.dto.CollaborationResponse
import com.neki.core.annotation.UseCase
import java.time.LocalDateTime

/**
 * fileName       : GetCollaborationFilterUseCase
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:54
 * description    : 콜라보 목록 필터 조회. 칩마다 자기 필터만 빼고 나머지 필터를 적용해 센다. 지금은 mock 데이터를 반환한다
 */
@UseCase
class GetCollaborationFilterUseCase {
    fun execute(filterGroup: CollaborationRequest.FilterGroup): CollaborationResponse.GetFilter {
        val now: LocalDateTime = LocalDateTime.now()

        val brandFilter: List<CollaborationResponse.GetFilter.BrandFilter> =
            CollaborationMockData.filter(filterGroup, now, applyBrand = false)
                .groupBy { it.brandId }
                .toSortedMap()
                .map { (brandId, items) ->
                    CollaborationResponse.GetFilter.BrandFilter(
                        id = brandId,
                        name = items.first().brandName,
                        count = items.size,
                    )
                }

        val statusCounts: Map<CollaborationResponse.StatusType, Int> =
            CollaborationMockData.filter(filterGroup, now, applyStatus = false)
                .groupingBy { it.status(now) }
                .eachCount()

        return CollaborationResponse.GetFilter(
            brandFilter = brandFilter,
            statusFilter = CollaborationResponse.StatusType.entries.map {
                CollaborationResponse.GetFilter.StatusFilter(type = it, count = statusCounts[it] ?: 0)
            },
        )
    }
}
