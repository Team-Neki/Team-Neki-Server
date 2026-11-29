package com.neki.admin.pose.application

import com.neki.admin.pose.application.dto.PoseAdminCommand
import com.neki.admin.pose.application.dto.PoseAdminResult
import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.CountedPage
import com.neki.core.exception.BusinessException
import com.neki.domain.media.dto.MediaCommand
import com.neki.domain.media.dto.MediaQuery
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.service.MediaService
import com.neki.domain.pose.dto.PoseCommand
import com.neki.domain.pose.dto.PoseQuery
import com.neki.domain.pose.models.Pose
import com.neki.domain.pose.service.PoseService
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * fileName       : AdminPoseFacade
 * author         : koo
 * date           : 2026. 8. 9. 오후 11:44
 * description    :
 */
@Service
@Transactional(readOnly = true)
class AdminPoseFacade(private val poseService: PoseService, private val mediaService: MediaService) {
    private val log: Logger = LoggerFactory.getLogger(javaClass)

    fun getPoses(query: PoseQuery.GetAllPoses): PoseAdminResult.GetPoses {
        val page: CountedPage<Pose> = poseService.listAllPoses(query)
        val keys: Map<Long, String> = mediaService.getActiveStorageKeys(
            MediaQuery.GetMediaMetadataList(ownerId = null, mediaIds = page.items.map { it.mediaId }),
        )
        return PoseAdminResult.GetPoses(
            headCount = query.headCount,
            totalCount = page.totalCount,
            totalPages = page.totalPages,
            poses = page.items.map {
                PoseAdminResult.GetPoses.PoseInfo(
                    id = it.id!!,
                    headCount = it.headCount,
                    memo = it.memo,
                    relation = it.relation,
                    sourceKey = it.sourceKey,
                    createdAt = it.createdAt!!,
                    storageKey = keys[it.mediaId],
                )
            },
        )
    }

    @Transactional
    fun uploadPoses(adminCommand: PoseAdminCommand.UploadPoses) {
        val mediaIdsByKey: Map<String, Long> =
            mediaService.getMediaIds(MediaQuery.GetMediaIds(adminCommand.uploads.map { it.storageKey }))
        // 공동 관리 포즈라 특정 사용자에게 귀속시키지 않는다. 업로더는 TB_MEDIA.owner_id 에 남는다
        val command = PoseCommand.UploadPoses(
            userId = null,
            uploads = adminCommand.uploads.map {
                PoseCommand.UploadPoses.Item(
                    mediaIdsByKey.getValue(it.storageKey),
                    it.headCount,
                    it.memo,
                    it.relation,
                    it.sourceKey,
                )
            },
        )
        val poses: List<Pose> = poseService.createPoses(command)
        val mediaIds = command.uploads.map { it.mediaId }
        poseService.validateMediaNotInUse(mediaIds)
        // 한 트랜잭션이라 충돌로 끝나면 media 확인도 함께 롤백된다
        poseService.validateSourceKeysNotRegistered(command)
        saveAll(poses, command)
        mediaService.confirmAdminUploads(MediaCommand.ConfirmAdminUploads(mediaIds, MediaType.POSE))
    }

    /**
     * 같은 sourceKey 를 동시에 등록하면(e.g. 등록 버튼 더블 클릭) 둘 다 사전 검사를 통과하고 나중 요청이 uk_pose_source_key 에서 실패한다.
     * TB_POSE 의 나머지 제약(relation CHECK, NOT NULL)은 앞에서 검증하므로, sourceKey 가 있는 요청의 무결성 위반은 키 충돌로 본다.
     */
    private fun saveAll(poses: List<Pose>, command: PoseCommand.UploadPoses) {
        try {
            poseService.saveAll(poses)
        } catch (e: DataIntegrityViolationException) {
            if (command.uploads.none { it.sourceKey != null }) throw e
            throw BusinessException(ResultCode.CONFLICT_POSE_SOURCE_KEY)
        }
    }

    // 복구 API 가 없는 변경이라 누가 어떤 포즈를 지웠는지 로그로 남긴다
    @Transactional
    fun deletePose(command: PoseCommand.DeletePose, adminId: Long) {
        val pose: Pose = poseService.deletePose(command)
        log.info(
            "[AdminPoseDelete] poseId={} sourceKey={} mediaId={} adminId={}",
            pose.id,
            pose.sourceKey,
            pose.mediaId,
            adminId,
        )
    }

    @Transactional
    fun updatePoseMedia(command: PoseAdminCommand.UpdatePoseMedia) {
        // 브랜드 수정처럼 없는 포즈는 storageKey 보다 먼저 NOT_FOUND 로 거른다
        poseService.getPose(command.poseId)
        val mediaId: Long =
            mediaService.getMediaIds(MediaQuery.GetMediaIds(listOf(command.storageKey))).getValue(command.storageKey)
        poseService.updatePoseMedia(PoseCommand.UpdatePoseMedia(command.poseId, mediaId))
        mediaService.confirmAdminUploads(MediaCommand.ConfirmAdminUploads(listOf(mediaId), MediaType.POSE))
    }
}
