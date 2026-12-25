package com.neki.admin.brand.application.dto

/**
 * 어드민 브랜드 입력. 로고는 storageKey 로 받고 Facade 가 mediaId 로 바꿔 도메인 BrandCommand 를 만든다.
 */
object AdminBrandCommand {
    /**
     * brandId 를 뺀 나머지는 null 이면 변경하지 않는다.
     */
    data class UpdateBrand(
        val brandId: Long,
        val name: String?,
        val storageKey: String?,
        val supportAndroidQr: Boolean?,
        val supportIosQr: Boolean?,
        val exposeToMap: Boolean?,
    )

    data class AddBrand(
        val name: String,
        val code: String,
        val storageKey: String,
        val supportAndroidQr: Boolean,
        val supportIosQr: Boolean,
        val exposeToMap: Boolean,
    )
}
