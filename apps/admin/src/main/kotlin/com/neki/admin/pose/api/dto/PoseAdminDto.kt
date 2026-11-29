package com.neki.admin.pose.api.dto

import com.neki.domain.pose.models.HeadCount
import com.neki.domain.pose.models.PoseRelation
import com.neki.domain.pose.models.PoseSourceKey
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/**
 * fileName       : PoseAdminDto
 * author         : koo
 * date           : 2026. 8. 9. 오후 11:40
 * description    :
 */
object PoseAdminDto {
    class Request {
        /**
         * headCount·relation 은 넘기지 않으면 거르지 않는다. relation 을 넘기면 관계가 없는 포즈는 빠진다.
         */
        data class GetPoses(
            val headCount: HeadCount? = null,
            val relation: PoseRelation? = null,
            @field:Min(value = 0, message = "page는 0 이상이어야 합니다.")
            val page: Int = DEFAULT_PAGE,
            @field:Min(value = 1, message = "size는 1 이상이어야 합니다.")
            @field:Max(value = MAX_SIZE, message = "size는 {value} 이하여야 합니다.")
            val size: Int = DEFAULT_SIZE,
        )

        /**
         * 미디어마다 S3 객체를 확인하는 동안 트랜잭션을 잡고 있으므로 한 번에 올리는 건수를 업로드 티켓 발급 상한과 같게 제한한다.
         */
        data class UploadPoses(
            @field:NotEmpty
            @field:Size(max = MAX_UPLOADS, message = "uploads는 {max}개 이하여야 합니다.")
            @field:Valid
            val uploads: List<Item>,
        ) {
            data class Item(
                // POST /admin/media/upload 가 내려준 storageKey. 요청 안 중복은 400 D-01
                @field:NotBlank(message = "storageKey는 필수 입력값입니다.")
                val storageKey: String?,
                val headCount: HeadCount,
                @field:Size(max = 255, message = "memo는 255자 이하여야 합니다.")
                val memo: String?,
                // 2인 포즈 관계. headCount 가 TWO 일 때만 보낼 수 있고 어기면 요청 전체가 400 D-01
                val relation: PoseRelation? = null,
                // 원본 키(PM media_key). 대소문자 구분. 요청 안 중복은 400 D-01, 이미 등록된 키는 409 D-18
                @field:Pattern(regexp = PoseSourceKey.REGEX, message = "sourceKey 형식이 올바르지 않습니다.")
                val sourceKey: String? = null,
            )
        }

        data class UpdatePoseMedia(
            @field:NotBlank(message = "storageKey는 필수 입력값입니다.")
            val storageKey: String?,
        )

        companion object {
            const val DEFAULT_PAGE = 0
            const val DEFAULT_SIZE = 10
            const val MAX_SIZE = 100L
            const val MAX_UPLOADS = 10
        }
    }

    class Response {
        /**
         * totalCount 는 현재 페이지가 아니라 조건에 맞는 전체 포즈 수다.
         */
        data class GetPoses(
            val headCount: HeadCount?,
            val totalCount: Long,
            val totalPages: Int,
            val poses: List<PoseInfo>,
        ) {
            data class PoseInfo(
                val id: Long,
                val headCount: HeadCount,
                val memo: String?,
                val relation: PoseRelation?,
                val sourceKey: String?,
                // 목록 정렬 기준(최신순)과 같은 등록 시각
                val createdAt: LocalDateTime,
                // 화면은 apps/api 의 /file/image/{storageKey} 로 조립한다. 업로드가 확인되지 않은 미디어면 null
                val storageKey: String?,
            )
        }
    }
}
