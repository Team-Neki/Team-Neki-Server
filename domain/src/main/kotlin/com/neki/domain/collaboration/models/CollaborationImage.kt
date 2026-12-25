package com.neki.domain.collaboration.models

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import java.io.Serializable

/**
 * fileName       : CollaborationImage
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Workflow 가 쓰는 tb_collaboration_image 의 읽기 전용 매핑
 */
@Entity
@Immutable
@Table(name = "tb_collaboration_image")
class CollaborationImage(
    @EmbeddedId
    val id: CollaborationImageId,

    @Column(name = "storage_key", nullable = false, length = 255)
    val storageKey: String,
)

@Embeddable
data class CollaborationImageId(
    @Column(name = "collaboration_id", nullable = false)
    val collaborationId: Long,

    /** 원문 순서. 0 부터 빈 번호 없이 매기며 0 이 대표 이미지다 */
    @Column(name = "image_order", nullable = false)
    val imageOrder: Int,
) : Serializable
