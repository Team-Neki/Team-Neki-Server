package com.neki.domain.collaboration.models

/**
 * fileName       : CollaborationBrand
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보에 붙일 브랜드. map 도메인의 브랜드 전체 조회 값이다. 로고가 없으면 logoStorageKey 가 null
 */
data class CollaborationBrand(val id: Long, val name: String, val logoStorageKey: String?)
