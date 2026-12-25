package com.neki.api.collaboration.api.dto

import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.domain.vo.Pagination
import com.neki.core.properties.AppProperties
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.CollaborationStatus
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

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

        fun toGetCollaborationQuery(userId: Long, collaborationId: Long): CollaborationQuery.GetCollaboration =
            CollaborationQuery.GetCollaboration(userId = userId, collaborationId = collaborationId)

        // sortFilter 는 DEFAULT 하나뿐이라 넘기지 않는다
        private fun toFilter(filterGroup: CollaborationRequest.FilterGroup): CollaborationQuery.Filter =
            CollaborationQuery.Filter(
                brandIds = filterGroup.brandFilter?.brands.orEmpty().map { it.brandId },
                statuses = filterGroup.statusFilter?.statuses.orEmpty().map {
                    CollaborationStatus.valueOf(it.type.name)
                },
                excludeIds = filterGroup.excludeCollaborationFilter?.collaborations.orEmpty().map {
                    it.collaborationId
                },
            )
    }

    @Component
    class ResponseConverter(private val appProperties: AppProperties) {
        companion object {
            private const val IMAGE_URL_PATH = "/file/image/"

            // 날짜만 저장하므로 mock 과 같이 시작은 그날 0시, 종료는 그날 23:59:59 로 내려준다
            private val END_OF_DAY: LocalTime = LocalTime.of(23, 59, 59)
        }

        fun toGetFilterResponse(result: CollaborationResult.GetFilter): CollaborationResponse.GetFilter =
            CollaborationResponse.GetFilter(
                brandFilter = result.brands.map {
                    CollaborationResponse.GetFilter.BrandFilter(id = it.id, name = it.name, count = it.count)
                },
                statusFilter = result.statuses.map {
                    CollaborationResponse.GetFilter.StatusFilter(type = toStatusType(it.status), count = it.count)
                },
            )

        fun toGetCollaborationsResponse(
            result: CollaborationResult.GetCollaborations,
        ): CollaborationResponse.GetCollaborations = CollaborationResponse.GetCollaborations(
            collaborations = result.collaborations.map {
                CollaborationResponse.GetCollaborations.Collaboration(
                    collaborationId = it.collaborationId,
                    collaborationImageUrl = toImageUrl(it.imageKeys.first()),
                    collaborationName = it.name,
                    brandId = it.brandId,
                    brandName = it.brandName,
                    brandImageUrl = it.brandLogoStorageKey?.let(::toImageUrl),
                    status = toStatusType(it.status),
                    startDate = toStartDate(it.startOn),
                    endDate = toEndDate(it.endOn),
                    isNew = it.isNew,
                )
            },
            hasNext = result.hasNext,
        )

        fun toGetCollaborationResponse(
            result: CollaborationResult.Collaboration,
        ): CollaborationResponse.GetCollaboration = CollaborationResponse.GetCollaboration(
            collaborationId = result.collaborationId,
            collaborationImages = result.imageKeys.map {
                CollaborationResponse.GetCollaboration.Image(toImageUrl(it))
            },
            collaborationName = result.name,
            brandId = result.brandId,
            brandImageUrl = result.brandLogoStorageKey?.let(::toImageUrl),
            brandName = result.brandName,
            status = toStatusType(result.status),
            startDate = toStartDate(result.startOn),
            endDate = toEndDate(result.endOn),
            isNew = result.isNew,
            description = result.description,
            sourceUrl = result.sourceUrl,
            sourceType = CollaborationResponse.GetCollaboration.SourceType.valueOf(result.sourceType.name),
        )

        private fun toStatusType(status: CollaborationStatus): CollaborationResponse.StatusType =
            CollaborationResponse.StatusType.valueOf(status.name)

        private fun toStartDate(date: LocalDate?): LocalDateTime? = date?.atStartOfDay()

        private fun toEndDate(date: LocalDate?): LocalDateTime? = date?.atTime(END_OF_DAY)

        private fun toImageUrl(storageKey: String): String = "${appProperties.server.url}$IMAGE_URL_PATH$storageKey"
    }
}
