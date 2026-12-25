package com.neki.domain.collaboration.client

/**
 * fileName       : MapClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : map 도메인 호출 인터페이스
 */
interface MapClient {

    /** brandIds 를 사용자의 지도 브랜드 필터와 같은 순서로 놓는다 */
    fun orderBrandIds(userId: Long, brandIds: List<Long>): List<Long>
}
