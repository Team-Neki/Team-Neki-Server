package com.neki.domain.publication.infra.persist.jpa

import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationVersion
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface JpaPublicationVersionRepository : JpaRepository<PublicationVersion, Long> {
    fun findByFeatureAndVersion(feature: PublicationFeature, version: Int): PublicationVersion?

    fun findAllByFeatureOrderByVersionDesc(feature: PublicationFeature, pageable: Pageable): Page<PublicationVersion>

    @Query("select max(v.version) from PublicationVersion v where v.feature = :feature")
    fun findMaxVersion(@Param("feature") feature: PublicationFeature): Int?

    // 이력 목록에 버전 번호만 붙이므로 content 를 읽지 않는다. 행은 [id, version]
    @Query("select v.id, v.version from PublicationVersion v where v.id in :ids")
    fun findVersionNumbers(@Param("ids") ids: Collection<Long>): List<Array<Any>>
}
