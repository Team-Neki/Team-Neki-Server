package com.neki.admin.map.application.dto

import com.neki.core.domain.vo.Pagination
import com.neki.domain.map.models.PhotoBoothSourceType

/**
 * fileName       : AdminPhotoBoothQuery
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 전체 부스 목록 조건. null 인 조건은 거르지 않는다
 */
object AdminPhotoBoothQuery {
    data class GetPhotoBooths(
        val brandId: Long?,
        val keyword: String?,
        val sourceType: PhotoBoothSourceType?,
        val pagination: Pagination,
    )
}
