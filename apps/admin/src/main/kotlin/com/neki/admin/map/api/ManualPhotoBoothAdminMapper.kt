package com.neki.admin.map.api

import com.neki.core.domain.vo.Pagination
import com.neki.domain.map.dto.ManualPhotoBoothCommand
import com.neki.domain.map.dto.ManualPhotoBoothQuery

fun ManualPhotoBoothAdminDto.Request.GetManualPhotoBooths.toQuery(): ManualPhotoBoothQuery.GetManualPhotoBooths =
    ManualPhotoBoothQuery.GetManualPhotoBooths(brandId, Pagination(page, size))

fun ManualPhotoBoothAdminDto.Request.AddManualPhotoBooth.toCommand(): ManualPhotoBoothCommand.AddManualPhotoBooth =
    ManualPhotoBoothCommand.AddManualPhotoBooth(brandId!!, branchName, address, phone, longitude!!, latitude!!)

fun ManualPhotoBoothAdminDto.Request.UpdateManualPhotoBooth.toCommand(
    manualPhotoBoothId: Long,
): ManualPhotoBoothCommand.UpdateManualPhotoBooth = ManualPhotoBoothCommand.UpdateManualPhotoBooth(
    manualPhotoBoothId,
    brandId,
    branchName,
    address,
    phone,
    longitude,
    latitude,
)
