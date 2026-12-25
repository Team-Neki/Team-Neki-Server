package com.neki.api.collaboration.api.dto

import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.domain.vo.Pagination
import com.neki.core.properties.AppProperties
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.CollaborationFilter
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * fileName       : CollaborationConverter
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Collaboration api layer converter
 */
object CollaborationConverter {
    @Component
    class RequestConverter {
        fun toGetCollaborationsQuery(
            userId: Long,
            request: CollaborationRequest.GetCollaborations,
        ): CollaborationQuery.GetCollaborations = CollaborationQuery.GetCollaborations(
            userId = userId,
            filter = toFilter(request.filterGroup),
            pagination = Pagination(page = request.page, size = request.size),
        )

        fun toGetFilterQuery(userId: Long, request: CollaborationRequest.GetFilter): CollaborationQuery.GetFilter =
            CollaborationQuery.GetFilter(userId = userId, filter = toFilter(request.filterGroup))

        // sortFilter 는 DEFAULT 하나뿐이라 넘기지 않는다
        private fun toFilter(filterGroup: CollaborationRequest.FilterGroup): CollaborationFilter = CollaborationFilter(
            brandIds = filterGroup.brandFilter?.brands.orEmpty().map { it.brandId }.toSet(),
            statuses = filterGroup.statusFilter?.statuses.orEmpty().map { it.type }.toSet(),
            excludeIds = filterGroup.excludeCollaborationFilter?.collaborations.orEmpty()
                .map { it.collaborationId }
                .toSet(),
        )
    }

    @Component
    class ResponseConverter(private val appProperties: AppProperties) {
        companion object {
            private const val IMAGE_URL_PATH = "/file/image/"
        }

        fun toGetCollaborationsResponse(
            result: CollaborationResult.GetCollaborations,
        ): CollaborationResponse.GetCollaborations = CollaborationResponse.GetCollaborations(
            collaborations = result.items.map { toCollaboration(it) },
            hasNext = result.hasNext,
        )

        fun toGetBannersResponse(result: CollaborationResult.GetBanners): CollaborationResponse.GetBanners =
            CollaborationResponse.GetBanners(collaborations = result.items.map { toCollaboration(it) })

        fun toGetFilterResponse(result: CollaborationResult.GetFilter): CollaborationResponse.GetFilter =
            CollaborationResponse.GetFilter(
                brandFilter = result.brandCounts.map { (brand, count) ->
                    CollaborationResponse.GetFilter.BrandFilter(id = brand.id, name = brand.name, count = count)
                },
                statusFilter = result.statusCounts.map { (status, count) ->
                    CollaborationResponse.GetFilter.StatusFilter(type = status, count = count)
                },
            )

        fun toGetCollaborationResponse(
            result: CollaborationResult.GetCollaboration,
        ): CollaborationResponse.GetCollaboration = CollaborationResponse.GetCollaboration(
            collaborationId = result.collaborationId,
            collaborationImages = result.imageStorageKeys.map {
                CollaborationResponse.GetCollaboration.Image(toImageUrl(it))
            },
            collaborationName = result.name,
            brandId = result.brand.id,
            brandImageUrl = result.brand.logoStorageKey?.let { toImageUrl(it) },
            brandName = result.brand.name,
            status = result.status,
            startDate = result.startDate?.atStartOfDay(),
            endDate = result.endDate?.let { toEndOfDay(it) },
            isNew = result.isNew,
            description = result.description,
            sourceUrl = result.sourceUrl,
            sourceType = result.sourceType,
        )

        private fun toCollaboration(
            item: CollaborationResult.Item,
        ): CollaborationResponse.GetCollaborations.Collaboration =
            CollaborationResponse.GetCollaborations.Collaboration(
                collaborationId = item.collaborationId,
                collaborationImageUrl = toImageUrl(item.mainImageStorageKey),
                collaborationName = item.name,
                brandId = item.brand.id,
                brandName = item.brand.name,
                brandImageUrl = item.brand.logoStorageKey?.let { toImageUrl(it) },
                status = item.status,
                startDate = item.startDate?.atStartOfDay(),
                endDate = item.endDate?.let { toEndOfDay(it) },
                isNew = item.isNew,
            )

        /** 종료일 당일 23:59:59 까지 노출한다 */
        private fun toEndOfDay(date: LocalDate): LocalDateTime = date.atTime(23, 59, 59)

        private fun toImageUrl(storageKey: String): String = "${appProperties.server.url}$IMAGE_URL_PATH$storageKey"
    }
}
