package com.neki.admin.map.api

import com.neki.core.domain.vo.Pagination
import com.neki.domain.map.dto.MapQuery

fun PhotoBoothAdminDto.Request.GetPhotoBooths.toQuery(): MapQuery.GetPhotoBooths =
    MapQuery.GetPhotoBooths(brandId, keyword?.trim()?.ifEmpty { null }, sourceType, Pagination(page, size))
