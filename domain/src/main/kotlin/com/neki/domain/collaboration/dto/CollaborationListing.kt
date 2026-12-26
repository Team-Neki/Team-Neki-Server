package com.neki.domain.collaboration.dto

import com.neki.core.domain.vo.CountedPage
import com.neki.domain.collaboration.models.Collaboration
import java.time.LocalDate

/** 관리자 목록 한 페이지 */
data class CollaborationListing(
    val page: CountedPage<Collaboration>,
    /** 브랜드 조건만 뺀 나머지 조건에 맞는 콜라보의 브랜드별 건수. 0건인 브랜드는 없다 */
    val countByBrandId: Map<Long, Int>,
    /** 상태를 거른 기준일. 응답의 상태도 이 날짜로 계산해야 자정에 걸친 요청에서 어긋나지 않는다 */
    val today: LocalDate,
)
