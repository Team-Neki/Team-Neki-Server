package com.neki.domain.publication.infra.persist

import com.neki.core.domain.vo.CountedPage
import com.neki.core.domain.vo.Pagination
import com.neki.domain.publication.dto.PublicationQuery
import com.neki.domain.publication.infra.persist.jpa.JpaPublicationHistoryRepository
import com.neki.domain.publication.infra.persist.jpa.JpaPublicationRepository
import com.neki.domain.publication.infra.persist.jpa.JpaPublicationVersionRepository
import com.neki.domain.publication.models.Publication
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationHistory
import com.neki.domain.publication.models.PublicationVersion
import com.neki.domain.publication.repository.PublicationRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class PublicationRepositoryAdapter(
    private val publicationRepository: JpaPublicationRepository,
    private val versionRepository: JpaPublicationVersionRepository,
    private val historyRepository: JpaPublicationHistoryRepository,
) : PublicationRepository {

    override fun findByFeature(feature: PublicationFeature): Publication? =
        publicationRepository.findByIdOrNull(feature)

    override fun findByFeatureForUpdate(feature: PublicationFeature): Publication? =
        publicationRepository.findForUpdate(feature)

    override fun findVersion(id: Long): PublicationVersion? = versionRepository.findByIdOrNull(id)

    override fun findVersion(feature: PublicationFeature, version: Int): PublicationVersion? =
        versionRepository.findByFeatureAndVersion(feature, version)

    override fun findVersions(query: PublicationQuery.GetVersions): CountedPage<PublicationVersion> =
        versionRepository.findAllByFeatureOrderByVersionDesc(query.feature, query.pagination.toPageRequest())
            .toCountedPage()

    override fun findMaxVersion(feature: PublicationFeature): Int = versionRepository.findMaxVersion(feature) ?: 0

    override fun findVersionNumbers(versionIds: Collection<Long>): Map<Long, Int> = if (versionIds.isEmpty()) {
        emptyMap()
    } else {
        versionRepository.findVersionNumbers(versionIds).associate { (id, version) -> id as Long to version as Int }
    }

    override fun saveVersion(version: PublicationVersion): PublicationVersion = versionRepository.save(version)

    override fun findHistory(query: PublicationQuery.GetHistory): CountedPage<PublicationHistory> =
        historyRepository.findAllByFeatureOrderByCreatedAtDescIdDesc(query.feature, query.pagination.toPageRequest())
            .toCountedPage()

    override fun saveHistory(history: PublicationHistory): PublicationHistory = historyRepository.save(history)

    private fun Pagination.toPageRequest(): PageRequest = PageRequest.of(page, size)

    private fun <T> Page<T>.toCountedPage(): CountedPage<T> = CountedPage(content, totalElements, size)
}
