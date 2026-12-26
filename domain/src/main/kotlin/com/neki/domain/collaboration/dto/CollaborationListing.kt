package com.neki.domain.collaboration.dto

import com.neki.core.domain.vo.CountedPage
import com.neki.domain.collaboration.models.Collaboration

/** 관리자 목록 한 페이지와, 브랜드 조건만 뺀 나머지 조건에 맞는 콜라보의 브랜드별 건수(0건인 브랜드는 없음) */
data class CollaborationListing(val page: CountedPage<Collaboration>, val countByBrandId: Map<Long, Int>)
