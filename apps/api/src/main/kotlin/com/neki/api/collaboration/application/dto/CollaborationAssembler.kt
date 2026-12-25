package com.neki.api.collaboration.application.dto

import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationCount
import com.neki.domain.collaboration.models.CollaborationStatus

/**
 * fileName       : CollaborationAssembler
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보에 브랜드를 붙여 결과로 조립한다
 */
object CollaborationAssembler {

    /**
     * brand 는 콜라보의 brandId 로 찾은 노출 브랜드다. 조회가 노출 브랜드로 좁혀져 있어 항상 있다.
     * 이름이 없으면(title, admin_title 모두 NULL) 응답의 이름이 비지 않게 브랜드 이름을 쓴다
     */
    fun toCollaboration(collaboration: Collaboration, brand: CollaborationBrand): CollaborationResult.Collaboration =
        CollaborationResult.Collaboration(
            collaborationId = collaboration.id,
            name = collaboration.name ?: brand.name,
            description = collaboration.description,
            brandId = brand.id,
            brandName = brand.name,
            brandLogoStorageKey = brand.logoStorageKey,
            status = collaboration.status,
            startOn = collaboration.startOn,
            endOn = collaboration.endOn,
            isNew = collaboration.isNew,
            sourceUrl = collaboration.sourceUrl,
            sourceType = collaboration.sourceType,
            imageKeys = collaboration.imageKeys,
        )

    /**
     * 0건인 칩도 내려준다. 브랜드는 ID 순, 상태는 ONGOING, UPCOMING, END 순
     */
    fun toFilter(brands: List<CollaborationBrand>, counts: List<CollaborationCount>): CollaborationResult.GetFilter {
        val brandCounts: Map<Long, Int> = counts.groupingBy { it.brandId }.fold(0) { sum, it -> sum + it.count }
        val statusCounts: Map<CollaborationStatus, Int> =
            counts.groupingBy { it.status }.fold(0) { sum, it -> sum + it.count }

        return CollaborationResult.GetFilter(
            brands = brands.sortedBy { it.id }.map {
                CollaborationResult.GetFilter.BrandCount(id = it.id, name = it.name, count = brandCounts[it.id] ?: 0)
            },
            statuses = CollaborationStatus.entries.map {
                CollaborationResult.GetFilter.StatusCount(status = it, count = statusCounts[it] ?: 0)
            },
        )
    }
}
