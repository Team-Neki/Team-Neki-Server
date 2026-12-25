package com.neki.domain.collaboration.models

/**
 * fileName       : CollaborationBrand
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 카드에 붙는 브랜드 정보. brand 도메인에서 가져온다
 */
data class CollaborationBrand(val id: Long, val name: String, val logoStorageKey: String?)
