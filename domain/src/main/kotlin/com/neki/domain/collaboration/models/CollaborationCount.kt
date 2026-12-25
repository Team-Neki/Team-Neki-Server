package com.neki.domain.collaboration.models

/**
 * fileName       : CollaborationCount
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 브랜드·상태별 콜라보 수. 필터 칩 집계에 쓴다
 */
data class CollaborationCount(val brandId: Long, val status: CollaborationStatus, val count: Int)
