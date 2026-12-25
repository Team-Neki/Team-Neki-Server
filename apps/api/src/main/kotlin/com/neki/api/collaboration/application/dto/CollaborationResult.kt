package com.neki.api.collaboration.application.dto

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

    data class GetCollaborations(val collaborations: List<Collaboration>, val hasNext: Boolean)

    /**
     * 목록 항목과 상세가 같이 쓴다. imageKeys 는 image_order 순이고 비어 있지 않다
     */
    data class Collaboration(
        val collaborationId: Long,
        val name: String,
        val description: String?,
        val brandId: Long,
        val brandName: String,
        val brandLogoStorageKey: String?,
        val status: CollaborationStatus,
        val startOn: LocalDate?,
        val endOn: LocalDate?,
        val isNew: Boolean,
        val sourceUrl: String,
        val sourceType: CollaborationSourceType,
        val imageKeys: List<String>,
    )

    data class GetFilter(val brands: List<BrandCount>, val statuses: List<StatusCount>) {
        data class BrandCount(val id: Long, val name: String, val count: Int)

        data class StatusCount(val status: CollaborationStatus, val count: Int)
    }
}
