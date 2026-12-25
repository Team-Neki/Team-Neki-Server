package com.neki.api.collaboration.application.dto

import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationSourceType
import com.neki.domain.collaboration.models.CollaborationStatus
import java.time.LocalDate

/**
 * fileName       : CollaborationResult
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Collaboration domain result
 */
object CollaborationResult {
    data class Item(
        val collaborationId: Long,
        val name: String,
        val mainImageStorageKey: String,
        val brand: CollaborationBrand,
        val status: CollaborationStatus,
        val startDate: LocalDate?,
        val endDate: LocalDate?,
        val isNew: Boolean,
    )

    data class GetCollaborations(val items: List<Item>, val hasNext: Boolean)

    data class GetBanners(val items: List<Item>)

    data class GetFilter(
        val brandCounts: Map<CollaborationBrand, Int>,
        val statusCounts: Map<CollaborationStatus, Int>,
    )

    data class GetCollaboration(
        val collaborationId: Long,
        val name: String,
        val imageStorageKeys: List<String>,
        val brand: CollaborationBrand,
        val status: CollaborationStatus,
        val startDate: LocalDate?,
        val endDate: LocalDate?,
        val isNew: Boolean,
        val description: String?,
        val sourceUrl: String,
        val sourceType: CollaborationSourceType,
    )
}
