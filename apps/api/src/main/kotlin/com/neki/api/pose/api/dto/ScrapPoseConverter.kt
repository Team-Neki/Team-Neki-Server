package com.neki.api.pose.api.dto

import com.neki.api.pose.application.dto.PoseResult
import com.neki.core.domain.vo.Pagination
import com.neki.core.domain.vo.SortOrder
import com.neki.core.properties.AppProperties
import com.neki.domain.pose.dto.PoseCommand
import com.neki.domain.pose.dto.PoseQuery
import org.springframework.stereotype.Component

/**
 * fileName       : ScrapPoseConverter
 * author         : koo
 * date           : 2026. 7. 21.
 * description    : ScrapPose api layer converter
 */
object ScrapPoseConverter {
    @Component
    class RequestConverter {
        fun toUpdatePoseScrapCommand(
            userId: Long,
            poseId: Long,
            request: PoseRequest.UpdatePoseScarp,
        ): PoseCommand.UpdatePoseScrap =
            PoseCommand.UpdatePoseScrap(userId = userId, poseId = poseId, scrap = request.scrap!!)

        fun toGetPoseScrapCommand(userId: Long, page: Int, size: Int, sortOrder: SortOrder): PoseQuery.GetScrapPoses =
            PoseQuery.GetScrapPoses(
                userId = userId,
                headCount = null,
                pagination = Pagination(page = page, size = size, sortOrder = sortOrder),
            )
    }

    @Component
    class ResponseConverter(private val appProperties: AppProperties) {
        companion object {
            private const val IMAGE_URL_PATH = "/file/image/"
        }

        fun toGetPosesResponse(result: PoseResult.GetPoses): PoseResponse.GetPoses = PoseResponse.GetPoses(
            totalCount = result.totalCount,
            items = result.poses.map {
                PoseResponse.GetPoses.Item(
                    poseId = it.poseId,
                    storageKey = it.storageKey,
                    headCount = it.headCount,
                    imageUrl = toImageUrl(it.storageKey),
                    scrap = it.scrap,
                    contentType = it.contentType,
                    width = it.width,
                    height = it.height,
                    createdAt = it.createdAt,
                    relation = it.relation,
                )
            },
            hasNext = result.hasNext,
        )

        private fun toImageUrl(storageKey: String): String = "${appProperties.server.url}${IMAGE_URL_PATH}$storageKey"
    }
}
