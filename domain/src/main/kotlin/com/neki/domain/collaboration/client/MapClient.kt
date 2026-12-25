package com.neki.domain.collaboration.client

import com.neki.domain.collaboration.models.CollaborationBrand

/**
 * fileName       : MapClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : map 도메인 호출 인터페이스
 */
interface MapClient {

    /** 지도에 노출 중인 브랜드 */
    fun findBrands(): List<CollaborationBrand>

    /** 지도에 노출 중인 브랜드를 사용자의 지도 브랜드 필터와 같은 순서로 돌려준다 */
    fun findOrderedBrands(userId: Long): List<CollaborationBrand>
}
