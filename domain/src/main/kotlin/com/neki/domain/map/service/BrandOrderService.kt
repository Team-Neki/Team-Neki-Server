package com.neki.domain.map.service

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.map.BrandOrderPolicy
import com.neki.domain.map.dto.MapCommand
import com.neki.domain.map.models.UserBrandOrder
import com.neki.domain.map.repository.UserBrandOrderRepository
import org.springframework.stereotype.Component

/**
 * fileName       : BrandOrderService
 * author         : koo
 * date           : 2026. 8. 10.
 * description    : 사용자별 브랜드 순서. 브랜드 정보는 brand 도메인이 갖고, 여기서는 ID 의 순서만 다룬다
 */
@Component
class BrandOrderService(private val userBrandOrderRepository: UserBrandOrderRepository) {

    fun orderBrandIds(userId: Long, brandIds: List<Long>): List<Long> =
        BrandOrderPolicy.sort(brandIds, userBrandOrderRepository.findSortOrderMapByUserId(userId))

    /** existingBrandIds 는 숨김 브랜드를 포함해 삭제되지 않은 모든 브랜드다 */
    fun updateBrandOrder(command: MapCommand.UpdateBrandOrder, existingBrandIds: Set<Long>) {
        val brandIds: List<Long> = command.brandIds

        // 숨김은 되돌릴 수 있는 상태라 거부하지 않는다. 조회가 숨김 브랜드를 거르므로 저장된 순서는 다시 노출될 때 쓰인다
        if (!existingBrandIds.containsAll(brandIds)) {
            throw BusinessException(ResultCode.NOT_FOUND)
        }

        val orders: List<UserBrandOrder> = UserBrandOrder.ofOrderedBrandIds(command.userId, brandIds)
        userBrandOrderRepository.replaceOrder(command.userId, orders)
    }
}
