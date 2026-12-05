package com.neki.domain.publication.dto

import com.neki.core.domain.vo.Pagination
import com.neki.domain.publication.models.PublicationFeature

object PublicationQuery {
    // 버전 번호 내림차순
    data class GetVersions(val feature: PublicationFeature, val pagination: Pagination)

    // 최신순
    data class GetHistory(val feature: PublicationFeature, val pagination: Pagination)
}
