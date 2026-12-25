package com.neki.admin.brand.api

import com.neki.admin.brand.application.dto.AdminBrandCommand
import com.neki.core.domain.vo.Pagination
import com.neki.domain.brand.dto.BrandQuery

/**
 * fileName       : BrandAdminMapper
 * author         : koo
 * date           : 2026. 8. 8. 오후 6:31
 * description    :
 */
fun BrandAdminDto.Request.GetBrands.toQuery(): BrandQuery.GetBrands =
    BrandQuery.GetBrands(supportsQr, exposeToMap, Pagination(page, size))

fun BrandAdminDto.Request.SearchBrands.toQuery(): BrandQuery.SearchBrands =
    BrandQuery.SearchBrands(keyword, Pagination(page, size))

fun toUpdateCommand(brandId: Long, request: BrandAdminDto.Request.UpdateBrand): AdminBrandCommand.UpdateBrand =
    AdminBrandCommand.UpdateBrand(
        brandId,
        request.name,
        request.storageKey,
        request.supportAndroidQr,
        request.supportIosQr,
        request.exposeToMap,
    )

fun BrandAdminDto.Request.AddBrand.toCommand(): AdminBrandCommand.AddBrand =
    AdminBrandCommand.AddBrand(name, code, storageKey!!, supportAndroidQr, supportIosQr, exposeToMap)
