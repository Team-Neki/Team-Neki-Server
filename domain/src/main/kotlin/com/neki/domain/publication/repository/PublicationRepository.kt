package com.neki.domain.publication.repository

import com.neki.core.domain.vo.CountedPage
import com.neki.domain.publication.dto.PublicationQuery
import com.neki.domain.publication.models.Publication
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationHistory
import com.neki.domain.publication.models.PublicationVersion

interface PublicationRepository {
    fun findByFeature(feature: PublicationFeature): Publication?

    // SELECT ... FOR UPDATE. 같은 기능의 버전 만들기·발행·스케줄 실행을 줄 세운다
    fun findByFeatureForUpdate(feature: PublicationFeature): Publication?

    fun findVersion(id: Long): PublicationVersion?

    fun findVersion(feature: PublicationFeature, version: Int): PublicationVersion?

    fun findVersions(query: PublicationQuery.GetVersions): CountedPage<PublicationVersion>

    // 버전이 없으면 0
    fun findMaxVersion(feature: PublicationFeature): Int

    // 버전 id -> 버전 번호
    fun findVersionNumbers(versionIds: Collection<Long>): Map<Long, Int>

    fun saveVersion(version: PublicationVersion): PublicationVersion

    fun findHistory(query: PublicationQuery.GetHistory): CountedPage<PublicationHistory>

    fun saveHistory(history: PublicationHistory): PublicationHistory
}
