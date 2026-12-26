package com.neki.domain.collaboration.infra.persist

import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.infra.persist.jpa.CollaborationQueryRepository
import com.neki.domain.collaboration.infra.persist.jpa.JpaCollaborationImageRepository
import com.neki.domain.collaboration.infra.persist.jpa.JpaCollaborationRepository
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationImage
import com.neki.domain.collaboration.repository.CollaborationRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

/**
 * fileName       : CollaborationRepositoryAdapter
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 조회 어댑터
 */
@Repository
class CollaborationRepositoryAdapter(
    private val jpaRepository: JpaCollaborationRepository,
    private val jpaImageRepository: JpaCollaborationImageRepository,
    private val queryRepository: CollaborationQueryRepository,
) : CollaborationRepository {

    override fun findAllExposed(): List<Collaboration> = jpaRepository.findAllExposed()

    override fun findExposedById(id: Long): Collaboration? = jpaRepository.findExposedById(id)

    override fun findImages(collaborationId: Long): List<CollaborationImage> =
        jpaImageRepository.findImages(collaborationId)

    override fun findMainImages(collaborationIds: List<Long>): List<CollaborationImage> =
        jpaImageRepository.findMainImages(collaborationIds)

    override fun findAll(query: CollaborationQuery.GetAllCollaborations): List<Collaboration> =
        queryRepository.findAll(query)

    override fun count(query: CollaborationQuery.GetAllCollaborations): Long = queryRepository.count(query)

    override fun findById(id: Long): Collaboration? = jpaRepository.findByIdOrNull(id)
}
