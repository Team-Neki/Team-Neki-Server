package com.neki.domain.publication.models

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityListeners
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.LocalDateTime

/**
 * 업로드 시도 이력 (V54). 성공·실패 모두 남기며 수정하지 않는다.
 */
@Entity
@Table(name = "TB_PUBLICATION_HISTORY")
@EntityListeners(AuditingEntityListener::class)
class PublicationHistory(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "feature", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    val feature: PublicationFeature,

    @Column(name = "version_id", nullable = false)
    val versionId: Long,

    @Column(name = "action", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    val action: PublicationAction,

    @Column(name = "result", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    val result: PublicationOutcome,

    // 실패 사유. 성공이면 null
    @Column(name = "message", nullable = true, length = 500)
    val message: String?,

    // 수동 발행한 관리자 TB_USERS.id. 스케줄러면 null
    @Column(name = "actor_id", nullable = true)
    val actorId: Long?,

    @Column(name = "s3_key", nullable = false, length = 300)
    val s3Key: String,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null,
)
