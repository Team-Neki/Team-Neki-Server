package com.neki.admin.pose.application.dto

import com.neki.domain.pose.models.HeadCount
import com.neki.domain.pose.models.PoseRelation

/**
 * 어드민 포즈 입력. 이미지는 storageKey 로 받고 Facade 가 mediaId 로 바꿔 도메인 PoseCommand 를 만든다.
 */
object AdminPoseCommand {
    data class UploadPoses(val uploads: List<Item>) {
        data class Item(
            val storageKey: String,
            val headCount: HeadCount,
            val memo: String?,
            val relation: PoseRelation?,
            val sourceKey: String?,
        )
    }

    data class UpdatePoseMedia(val poseId: Long, val storageKey: String)
}
