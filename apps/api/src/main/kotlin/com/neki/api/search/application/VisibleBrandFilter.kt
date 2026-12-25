package com.neki.api.search.application

import com.neki.core.annotation.UseCase
import com.neki.domain.search.client.BrandClient

@UseCase
class VisibleBrandFilter(private val brandClient: BrandClient) {

    fun allVisibleIds(): List<Long> = brandClient.findVisibleBrandIds(null)

    fun filter(brandIds: List<Long>): List<Long> {
        if (brandIds.isEmpty()) return emptyList()

        val visibleBrandIds = brandClient.findVisibleBrandIds(brandIds).toSet()
        return brandIds.filter { it in visibleBrandIds }
    }
}
