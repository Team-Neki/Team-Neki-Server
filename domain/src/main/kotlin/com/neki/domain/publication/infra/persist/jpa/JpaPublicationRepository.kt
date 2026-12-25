package com.neki.domain.publication.infra.persist.jpa

import com.neki.domain.publication.models.Publication
import com.neki.domain.publication.models.PublicationFeature
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface JpaPublicationRepository : JpaRepository<Publication, PublicationFeature> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Publication p where p.feature = :feature")
    fun findForUpdate(@Param("feature") feature: PublicationFeature): Publication?
}
