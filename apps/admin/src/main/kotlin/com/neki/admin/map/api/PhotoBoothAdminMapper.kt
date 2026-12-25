package com.neki.admin.map.api

import com.neki.admin.map.application.dto.AdminPhotoBoothQuery
import com.neki.core.domain.vo.Pagination

fun PhotoBoothAdminDto.Request.GetPhotoBooths.toQuery(): AdminPhotoBoothQuery.GetPhotoBooths =
    AdminPhotoBoothQuery.GetPhotoBooths(brandId, keyword?.trim()?.ifEmpty { null }, sourceType, Pagination(page, size))
