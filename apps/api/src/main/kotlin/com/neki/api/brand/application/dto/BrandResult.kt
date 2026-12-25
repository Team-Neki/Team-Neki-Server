package com.neki.api.brand.application.dto

/**
 * fileName       : BrandResult
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 브랜드 조회 결과. 고객용 API 가 아니라 다른 도메인의 어댑터가 쓴다
 */
object BrandResult {
    data class GetBrand(val id: Long, val name: String, val code: String)

    /** 로고 media 가 아직 없으면 logoStorageKey 가 null 이다 */
    data class GetBrandWithLogo(val id: Long, val name: String, val code: String, val logoStorageKey: String?)
}
