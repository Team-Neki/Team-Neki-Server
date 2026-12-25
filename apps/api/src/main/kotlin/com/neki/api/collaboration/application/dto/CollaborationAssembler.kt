package com.neki.api.collaboration.application.dto

import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationFeed
import com.neki.domain.collaboration.models.CollaborationImage
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.time.LocalDate

/**
 * fileName       : CollaborationAssembler
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보에 이미지와 브랜드를 붙여 응답 항목으로 조립한다
 */
object CollaborationAssembler {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    /**
     * Workflow 는 이미지가 없는 게시물을 반영하지 않는다. 그래도 대표 이미지가 없으면 목록 전체를 실패시키지 않고 그 항목만 뺀다.
     */
    fun toItems(
        collaborations: List<Collaboration>,
        mainImages: List<CollaborationImage>,
        feed: CollaborationFeed,
    ): List<CollaborationResult.Item> {
        val mainImageById: Map<Long, CollaborationImage> = mainImages.associateBy { it.id.collaborationId }

        return collaborations.mapNotNull { collaboration ->
            val mainImage: CollaborationImage = mainImageById[collaboration.id]
                ?: run {
                    log.warn("Collaboration has no main image. collaborationId={}", collaboration.id)
                    return@mapNotNull null
                }
            val brand: CollaborationBrand = feed.brandOf(collaboration)

            CollaborationResult.Item(
                collaborationId = collaboration.id,
                name = nameOf(collaboration, brand),
                mainImageStorageKey = mainImage.storageKey,
                brand = brand,
                status = collaboration.statusOn(feed.today),
                startDate = collaboration.startDate,
                endDate = collaboration.endDate,
                isNew = collaboration.isNewOn(feed.today),
            )
        }
    }

    fun toDetail(
        collaboration: Collaboration,
        images: List<CollaborationImage>,
        brand: CollaborationBrand,
        today: LocalDate,
    ): CollaborationResult.GetCollaboration = CollaborationResult.GetCollaboration(
        collaborationId = collaboration.id,
        name = nameOf(collaboration, brand),
        imageStorageKeys = images.map { it.storageKey },
        brand = brand,
        status = collaboration.statusOn(today),
        startDate = collaboration.startDate,
        endDate = collaboration.endDate,
        isNew = collaboration.isNewOn(today),
        description = collaboration.description,
        sourceUrl = collaboration.sourceUrl,
        sourceType = collaboration.sourceType,
    )

    // 제목은 enrich 가 다시 돌기 전의 행에만 없다
    private fun nameOf(collaboration: Collaboration, brand: CollaborationBrand): String =
        collaboration.displayTitle ?: brand.name
}
