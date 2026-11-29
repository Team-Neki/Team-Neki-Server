package com.neki.admin.pose.api.dto

import com.neki.admin.pose.application.dto.PoseAdminCommand
import com.neki.admin.pose.application.dto.PoseAdminResult
import com.neki.core.domain.vo.Pagination
import com.neki.domain.pose.dto.PoseCommand
import com.neki.domain.pose.dto.PoseQuery

object PoseAdminConverter {
    fun toQuery(request: PoseAdminDto.Request.GetPoses): PoseQuery.GetAllPoses =
        PoseQuery.GetAllPoses(request.headCount, Pagination(request.page, request.size), request.relation)

    fun toCommand(request: PoseAdminDto.Request.UploadPoses): PoseAdminCommand.UploadPoses =
        PoseAdminCommand.UploadPoses(
            uploads = request.uploads.map {
                PoseAdminCommand.UploadPoses.Item(it.storageKey!!, it.headCount, it.memo, it.relation, it.sourceKey)
            },
        )

    fun toCommand(poseId: Long, request: PoseAdminDto.Request.UpdatePoseMedia): PoseAdminCommand.UpdatePoseMedia =
        PoseAdminCommand.UpdatePoseMedia(poseId, request.storageKey!!)

    fun toDeleteCommand(poseId: Long): PoseCommand.DeletePose = PoseCommand.DeletePose(poseId)

    fun toResponse(result: PoseAdminResult.GetPoses): PoseAdminDto.Response.GetPoses = PoseAdminDto.Response.GetPoses(
        headCount = result.headCount,
        totalCount = result.totalCount,
        totalPages = result.totalPages,
        poses = result.poses.map {
            PoseAdminDto.Response.GetPoses.PoseInfo(
                id = it.id,
                headCount = it.headCount,
                memo = it.memo,
                relation = it.relation,
                sourceKey = it.sourceKey,
                createdAt = it.createdAt,
                storageKey = it.storageKey,
            )
        },
    )
}
