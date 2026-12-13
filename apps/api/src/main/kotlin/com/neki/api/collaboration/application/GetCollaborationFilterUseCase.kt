package com.neki.api.collaboration.application

import com.neki.api.collaboration.api.dto.CollaborationRequest
import com.neki.api.collaboration.api.dto.CollaborationResponse
import com.neki.core.annotation.UseCase
import java.time.LocalDateTime

/**
 * fileName       : GetCollaborationFilterUseCase
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:54
 * description    : 콜라보 목록 필터 조회. filterGroup 을 전부 적용한 현재 목록 안에서 칩마다 센다.
 *                  0건인 칩도 내려준다. 지금은 mock 데이터를 반환한다
 */
@UseCase
class GetCollaborationFilterUseCase {
    fun execute(filterGroup: CollaborationRequest.FilterGroup): CollaborationResponse.GetFilter {
        val now: LocalDateTime = LocalDateTime.now()
        val filtered: List<CollaborationMockData.Item> = CollaborationMockData.filter(filterGroup, now)
        val brandCounts: Map<Long, Int> = filtered.groupingBy { it.brandId }.eachCount()
        val statusCounts: Map<CollaborationResponse.StatusType, Int> = filtered.groupingBy {
            it.status(now)
        }.eachCount()

        return CollaborationResponse.GetFilter(
            brandFilter = CollaborationMockData.brands.map { (brandId, name) ->
                CollaborationResponse.GetFilter.BrandFilter(
                    id = brandId,
                    name = name,
                    count = brandCounts[brandId] ?: 0,
                )
            },
            statusFilter = CollaborationResponse.StatusType.entries.map {
                CollaborationResponse.GetFilter.StatusFilter(type = it, count = statusCounts[it] ?: 0)
            },
        )
    }
}
