package com.neki.admin.publication.api.dto

import com.neki.domain.publication.models.PublicationAction
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationOutcome
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.time.LocalDateTime

object PublicationAdminDto {
    class Request {
        /**
         * 넘기지 않은 값은 바꾸지 않는다. s3Prefix 는 앞뒤 공백과 끝 슬래시를 지운 뒤 영문·숫자로 시작하는
         * 영문·숫자·/_.- 200자 이하이며 // 가 없어야 한다. scheduleIntervalMinutes 는 1~1440. 어기면 400 D-01.
         */
        data class UpdateSettings(
            val s3Prefix: String? = null,
            val scheduleEnabled: Boolean? = null,
            val scheduleIntervalMinutes: Int? = null,
        )

        // note 는 앞뒤 공백을 지운 뒤 255자 이하. 비면 null
        data class CreateVersion(val note: String? = null)

        data class GetPage(
            @field:Min(value = 0, message = "page는 0 이상이어야 합니다.")
            val page: Int = DEFAULT_PAGE,
            @field:Min(value = 1, message = "size는 1 이상이어야 합니다.")
            @field:Max(value = MAX_SIZE, message = "size는 {value} 이하여야 합니다.")
            val size: Int = DEFAULT_SIZE,
        )

        companion object {
            const val DEFAULT_PAGE = 0
            const val DEFAULT_SIZE = 20
            const val MAX_SIZE = 100L
        }
    }

    class Response {
        data class PublicationInfo(
            val feature: PublicationFeature,
            val s3Prefix: String,
            val scheduleEnabled: Boolean,
            val scheduleIntervalMinutes: Int,
            val activeVersion: VersionInfo?,
            // 스케줄 실행이 마지막으로 확인한 시각(분 단위). 확인한 적 없으면 null
            val lastScheduledAt: LocalDateTime?,
        )

        data class VersionInfo(
            val id: Long,
            val version: Int,
            // 본문 UTF-8 바이트의 sha256 hex
            val checksum: String,
            val sizeBytes: Long,
            val note: String?,
            // 만든 관리자 이메일. 알 수 없으면 null
            val createdBy: String?,
            val createdAt: LocalDateTime,
            val active: Boolean,
            // 마지막으로 업로드에 성공한 키. 올린 적 없으면 null
            val s3Key: String?,
        )

        // 버전 번호 내림차순
        data class GetVersions(val totalCount: Long, val totalPages: Int, val versions: List<VersionInfo>)

        // 접수된 발행 실행(Prefect flow run) id. 결과는 발행 이력에 남는다
        data class PublishRequested(val runId: String)

        data class HistoryInfo(
            val id: Long,
            val action: PublicationAction,
            val version: Int,
            val result: PublicationOutcome,
            // 실패 사유
            val message: String?,
            // 발행을 요청한 관리자 이메일. 스케줄 실행이거나 Prefect 에서 직접 실행했거나 알 수 없으면 null
            val actor: String?,
            val s3Key: String,
            val createdAt: LocalDateTime,
        )

        // 최신순
        data class GetHistory(val totalCount: Long, val totalPages: Int, val history: List<HistoryInfo>)
    }
}
