package com.neki.admin.pose.api.controller

import com.neki.admin.pose.api.dto.PoseAdminConverter
import com.neki.admin.pose.api.dto.PoseAdminDto
import com.neki.admin.pose.application.AdminPoseFacade
import com.neki.admin.pose.application.dto.PoseAdminResult
import com.neki.core.api.dto.BaseResponse
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * fileName       : PoseAdminController
 * author         : koo
 * date           : 2026. 8. 9. 오후 11:40
 * description    :
 */
@RestController
@RequestMapping("/admin/pose")
class PoseAdminController(private val poseAdminFacade: AdminPoseFacade) {

    @GetMapping
    fun getPoses(@Valid request: PoseAdminDto.Request.GetPoses): BaseResponse<PoseAdminDto.Response.GetPoses> {
        val result: PoseAdminResult.GetPoses = poseAdminFacade.getPoses(PoseAdminConverter.toQuery(request))
        return BaseResponse(data = PoseAdminConverter.toResponse(result))
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    fun uploadPoses(@RequestBody @Valid request: PoseAdminDto.Request.UploadPoses): BaseResponse<Any> {
        poseAdminFacade.uploadPoses(PoseAdminConverter.toCommand(request))
        return BaseResponse(data = null)
    }

    @Operation(
        summary = "포즈 삭제",
        description = """
            soft delete 라 앱의 포즈 목록·상세·랜덤·스크랩 목록에서 빠지고, 사용자 스크랩과 이미지는 남는다.
            삭제된 포즈의 sourceKey 는 다시 등록할 수 있다. 없거나 이미 삭제된 포즈면 400 D-04 다.
        """,
    )
    @DeleteMapping("/{poseId}")
    fun deletePose(
        @AuthenticationPrincipal(expression = "userId") adminId: Long,
        @PathVariable poseId: Long,
    ): BaseResponse<Any> {
        poseAdminFacade.deletePose(PoseAdminConverter.toDeleteCommand(poseId), adminId)
        return BaseResponse(data = null)
    }

    @PatchMapping("/{poseId}")
    fun updatePoseMedia(
        @RequestBody @Valid request: PoseAdminDto.Request.UpdatePoseMedia,
        @PathVariable poseId: Long,
    ): BaseResponse<Any> {
        poseAdminFacade.updatePoseMedia(PoseAdminConverter.toCommand(poseId, request))
        return BaseResponse(data = null)
    }
}
