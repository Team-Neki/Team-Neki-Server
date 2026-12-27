package com.neki.admin.publication.application.dto

import com.neki.domain.publication.models.PublicationAction
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationOutcome
import java.time.LocalDateTime

object AdminPublicationResult {
    data class PublicationInfo(
        val feature: PublicationFeature,
        val s3Prefix: String,
        val scheduleEnabled: Boolean,
        val scheduleIntervalMinutes: Int,
        val activeVersion: VersionInfo?,
        val lastScheduledAt: LocalDateTime?,
    )

    data class VersionInfo(
        val id: Long,
        val version: Int,
        val checksum: String,
        val sizeBytes: Long,
        val note: String?,
        val createdBy: String?,
        val createdAt: LocalDateTime,
        val active: Boolean,
        val s3Key: String?,
    )

    data class GetVersions(val totalCount: Long, val totalPages: Int, val versions: List<VersionInfo>)

    data class PublishRequested(val runId: String)

    data class HistoryInfo(
        val id: Long,
        val action: PublicationAction,
        val version: Int,
        val result: PublicationOutcome,
        val message: String?,
        val actor: String?,
        val s3Key: String,
        val createdAt: LocalDateTime,
    )

    data class GetHistory(val totalCount: Long, val totalPages: Int, val history: List<HistoryInfo>)
}
