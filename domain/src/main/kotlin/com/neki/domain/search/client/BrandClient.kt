package com.neki.domain.search.client

/**
 * fileName       : BrandClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : brand 도메인 호출 인터페이스
 */
interface BrandClient {

    /** null 이면 모든 노출 브랜드, ID 목록을 주면 그중 노출 브랜드만 반환한다. */
    fun findVisibleBrandIds(ids: List<Long>?): List<Long>
}
