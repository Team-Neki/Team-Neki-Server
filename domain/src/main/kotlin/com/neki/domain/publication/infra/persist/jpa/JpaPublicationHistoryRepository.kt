package com.neki.domain.publication.infra.persist.jpa

import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationHistory
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface JpaPublicationHistoryRepository : JpaRepository<PublicationHistory, Long> {
    fun findAllByFeatureOrderByCreatedAtDescIdDesc(
        feature: PublicationFeature,
        pageable: Pageable,
    ): Page<PublicationHistory>
}
