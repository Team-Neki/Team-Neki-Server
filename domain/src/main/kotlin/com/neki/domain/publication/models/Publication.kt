package com.neki.domain.publication.models

import com.neki.core.domain.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime

/**
 * 기능별 발행 설정과 활성 버전 (V54). 활성 버전은 S3 매니페스트 없이 이 행이 가리킨다. 행은 마이그레이션이 넣는다.
 */
@Entity
@Table(name = "TB_PUBLICATION")
class Publication(
    @Id
    @Column(name = "feature", length = 30)
    @Enumerated(EnumType.STRING)
    val feature: PublicationFeature,

    // 끝 슬래시 없이 저장한다. e.g. search/dictionary
    @Column(name = "s3_prefix", nullable = false, length = 200)
    var s3Prefix: String,

    @Column(name = "schedule_enabled", nullable = false)
    var scheduleEnabled: Boolean,

    @Column(name = "schedule_interval_minutes", nullable = false)
    var scheduleIntervalMinutes: Int,

    // 마지막으로 업로드에 성공한 수동 발행 버전. 업로드 실패는 바꾸지 않는다
    @Column(name = "active_version_id", nullable = true)
    var activeVersionId: Long? = null,

    @Column(name = "last_scheduled_at", nullable = true)
    var lastScheduledAt: LocalDateTime? = null,
) : BaseTimeEntity() {

    // e.g. search/dictionary/versions/7/dictionary.json
    fun objectKey(version: Int): String = "$s3Prefix/versions/$version/${feature.name.lowercase()}.json"

    // null 인 값은 바꾸지 않는다
    fun updateSettings(s3Prefix: String?, scheduleEnabled: Boolean?, scheduleIntervalMinutes: Int?) {
        s3Prefix?.let { this.s3Prefix = it }
        scheduleEnabled?.let { this.scheduleEnabled = it }
        scheduleIntervalMinutes?.let { this.scheduleIntervalMinutes = it }
    }

    fun activate(versionId: Long) {
        activeVersionId = versionId
    }

    fun isDue(now: LocalDateTime): Boolean = scheduleEnabled &&
        activeVersionId != null &&
        lastScheduledAt?.let { !it.plusMinutes(scheduleIntervalMinutes.toLong()).isAfter(now) } ?: true

    fun markScheduled(now: LocalDateTime) {
        lastScheduledAt = now
    }
}
