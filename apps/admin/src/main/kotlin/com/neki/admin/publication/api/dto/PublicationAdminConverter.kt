package com.neki.admin.publication.api.dto

import com.neki.admin.publication.application.dto.AdminPublicationResult
import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.Pagination
import com.neki.core.exception.BusinessException
import com.neki.domain.publication.dto.PublicationCommand
import com.neki.domain.publication.dto.PublicationQuery
import com.neki.domain.publication.models.PublicationFeature

object PublicationAdminConverter {
    // 경로는 기능 이름 소문자다. e.g. dictionary -> DICTIONARY. 모르는 기능이면 400 D-01
    fun toFeature(path: String): PublicationFeature =
        PublicationFeature.entries.firstOrNull { it.name.lowercase() == path }
            ?: throw BusinessException(ResultCode.INVALID_PARAMETER)

    fun toCommand(
        feature: PublicationFeature,
        request: PublicationAdminDto.Request.UpdateSettings,
    ): PublicationCommand.UpdateSettings = PublicationCommand.UpdateSettings(
        feature,
        request.s3Prefix,
        request.scheduleEnabled,
        request.scheduleIntervalMinutes,
    )

    fun toCommand(
        feature: PublicationFeature,
        adminId: Long,
        request: PublicationAdminDto.Request.CreateVersion?,
    ): PublicationCommand.CreateVersion = PublicationCommand.CreateVersion(feature, request?.note, adminId)

    fun toVersionsQuery(
        feature: PublicationFeature,
        request: PublicationAdminDto.Request.GetPage,
    ): PublicationQuery.GetVersions = PublicationQuery.GetVersions(feature, Pagination(request.page, request.size))

    fun toHistoryQuery(
        feature: PublicationFeature,
        request: PublicationAdminDto.Request.GetPage,
    ): PublicationQuery.GetHistory = PublicationQuery.GetHistory(feature, Pagination(request.page, request.size))

    fun toResponse(result: AdminPublicationResult.PublicationInfo): PublicationAdminDto.Response.PublicationInfo =
        PublicationAdminDto.Response.PublicationInfo(
            feature = result.feature,
            s3Prefix = result.s3Prefix,
            scheduleEnabled = result.scheduleEnabled,
            scheduleIntervalMinutes = result.scheduleIntervalMinutes,
            activeVersion = result.activeVersion?.let { toResponse(it) },
            lastScheduledAt = result.lastScheduledAt,
        )

    fun toResponse(result: AdminPublicationResult.VersionInfo): PublicationAdminDto.Response.VersionInfo =
        PublicationAdminDto.Response.VersionInfo(
            id = result.id,
            version = result.version,
            checksum = result.checksum,
            sizeBytes = result.sizeBytes,
            note = result.note,
            createdBy = result.createdBy,
            createdAt = result.createdAt,
            active = result.active,
            s3Key = result.s3Key,
        )

    fun toResponse(result: AdminPublicationResult.PublishRequested): PublicationAdminDto.Response.PublishRequested =
        PublicationAdminDto.Response.PublishRequested(result.runId)

    fun toResponse(result: AdminPublicationResult.GetVersions): PublicationAdminDto.Response.GetVersions =
        PublicationAdminDto.Response.GetVersions(
            result.totalCount,
            result.totalPages,
            result.versions.map {
                toResponse(it)
            },
        )

    fun toResponse(result: AdminPublicationResult.GetHistory): PublicationAdminDto.Response.GetHistory =
        PublicationAdminDto.Response.GetHistory(
            result.totalCount,
            result.totalPages,
            result.history.map {
                PublicationAdminDto.Response.HistoryInfo(
                    id = it.id,
                    action = it.action,
                    version = it.version,
                    result = it.result,
                    message = it.message,
                    actor = it.actor,
                    s3Key = it.s3Key,
                    createdAt = it.createdAt,
                )
            },
        )
}
