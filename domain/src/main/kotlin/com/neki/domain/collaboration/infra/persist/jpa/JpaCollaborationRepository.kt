package com.neki.domain.collaboration.infra.persist.jpa

import com.neki.domain.collaboration.models.Collaboration
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

/**
 * fileName       : JpaCollaborationRepository
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 JPA repository
 */
interface JpaCollaborationRepository : JpaRepository<Collaboration, Long> {

    @Query("SELECT c FROM Collaboration c WHERE c.adminHidden = false")
    fun findAllExposed(): List<Collaboration>

    @Query("SELECT c FROM Collaboration c WHERE c.id = :id AND c.adminHidden = false")
    fun findExposedById(id: Long): Collaboration?
}
