package com.neki.domain.map.dto

import com.neki.core.domain.vo.Pagination

object ManualPhotoBoothQuery {
    /**
     * brandId 는 null 이면 거르지 않는다.
     */
    data class GetManualPhotoBooths(val brandId: Long?, val pagination: Pagination)
}
