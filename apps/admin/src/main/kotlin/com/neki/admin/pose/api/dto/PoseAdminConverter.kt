package com.neki.admin.pose.api.dto

import com.neki.admin.pose.application.dto.AdminPoseCommand
import com.neki.admin.pose.application.dto.AdminPoseResult
import com.neki.core.domain.vo.Pagination
import com.neki.domain.pose.dto.PoseCommand
import com.neki.domain.pose.dto.PoseQuery

object PoseAdminConverter {
    fun toQuery(request: PoseAdminDto.Request.GetPoses): PoseQuery.GetAllPoses =
        PoseQuery.GetAllPoses(request.headCount, Pagination(request.page, request.size), request.relation)

    fun toCommand(request: PoseAdminDto.Request.UploadPoses): AdminPoseCommand.UploadPoses =
        AdminPoseCommand.UploadPoses(
            uploads = request.uploads.map {
                AdminPoseCommand.UploadPoses.Item(it.storageKey!!, it.headCount, it.memo, it.relation, it.sourceKey)
            },
        )

    fun toCommand(poseId: Long, request: PoseAdminDto.Request.UpdatePoseMedia): AdminPoseCommand.UpdatePoseMedia =
        AdminPoseCommand.UpdatePoseMedia(poseId, request.storageKey!!)

    fun toDeleteCommand(poseId: Long): PoseCommand.DeletePose = PoseCommand.DeletePose(poseId)

    fun toResponse(result: AdminPoseResult.GetPoses): PoseAdminDto.Response.GetPoses = PoseAdminDto.Response.GetPoses(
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
