package com.neki.domain.collaboration.infra.persist.jpa

import com.neki.domain.collaboration.models.CollaborationImage
import com.neki.domain.collaboration.models.CollaborationImageId
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

/**
 * fileName       : JpaCollaborationImageRepository
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 이미지 JPA repository
 */
interface JpaCollaborationImageRepository : JpaRepository<CollaborationImage, CollaborationImageId> {

    @Query("SELECT i FROM CollaborationImage i WHERE i.id.collaborationId = :collaborationId ORDER BY i.id.imageOrder")
    fun findImages(collaborationId: Long): List<CollaborationImage>

    @Query("SELECT i FROM CollaborationImage i WHERE i.id.collaborationId IN :collaborationIds AND i.id.imageOrder = 0")
    fun findMainImages(collaborationIds: List<Long>): List<CollaborationImage>
}
