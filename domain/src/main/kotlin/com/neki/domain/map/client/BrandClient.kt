package com.neki.domain.map.client

import com.neki.domain.map.models.MapBrandWithLogo
import com.neki.domain.map.models.MapBrands

/**
 * fileName       : BrandClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : brand 도메인 호출 인터페이스
 */
interface BrandClient {

    /** 지도에 노출 중인 브랜드 */
    fun findVisibleBrands(): MapBrands

    /** 지도에 노출 중인 브랜드와 로고 */
    fun findVisibleBrandsWithLogo(): List<MapBrandWithLogo>

    /** 삭제되지 않은 모든 브랜드 ID. 숨김 브랜드도 들어 있다 */
    fun findAllBrandIds(): Set<Long>
}
