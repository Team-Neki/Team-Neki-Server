package com.neki.domain.collaboration.client

import com.neki.domain.collaboration.models.CollaborationBrand

/**
 * fileName       : MapClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : map 도메인이 정본인 브랜드를 받아오는 인터페이스
 */
interface MapClient {

    /**
     * 브랜드 전체 조회와 같은 브랜드(삭제되지 않고 노출 중인 브랜드)와 로고
     */
    fun findBrands(userId: Long): List<CollaborationBrand>
}
