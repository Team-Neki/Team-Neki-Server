package com.neki.domain.collaboration.client

import com.neki.domain.collaboration.models.CollaborationBrand

/**
 * fileName       : BrandClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : brand 도메인 호출 인터페이스
 */
interface BrandClient {

    /** 지도에 노출 중인 브랜드 */
    fun findBrands(): List<CollaborationBrand>
}
