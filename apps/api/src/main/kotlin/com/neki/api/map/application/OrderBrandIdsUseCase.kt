package com.neki.api.map.application

import com.neki.core.annotation.UseCase
import com.neki.domain.map.dto.MapQuery
import com.neki.domain.map.service.BrandOrderService

/**
 * fileName       : OrderBrandIdsUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 브랜드 ID 를 사용자가 정한 순서로 놓는다. 다른 도메인이 브랜드 칩의 순서를 지도와 맞출 때 쓴다
 */
@UseCase
class OrderBrandIdsUseCase(private val brandOrderService: BrandOrderService) {

    fun execute(query: MapQuery.OrderBrandIds): List<Long> =
        brandOrderService.orderBrandIds(query.userId, query.brandIds)
}
