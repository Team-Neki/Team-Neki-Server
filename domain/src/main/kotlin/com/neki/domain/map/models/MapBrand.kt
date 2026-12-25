package com.neki.domain.map.models

/**
 * fileName       : MapBrand
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 지도가 쓰는 브랜드 정보. brand 도메인에서 가져온다. code 는 포토부스 키의 platform 과 같다 (V38)
 */
data class MapBrand(val id: Long, val name: String, val code: String)

/** 로고까지 붙인 브랜드. 로고 media 가 아직 없으면 logoStorageKey 가 null 이다 */
data class MapBrandWithLogo(val brand: MapBrand, val logoStorageKey: String?)

/**
 * 지도에 노출 중인 브랜드. 부스 조회가 이 브랜드의 부스만 남기고 브랜드 이름을 붙이는 데 쓴다
 */
data class MapBrands(private val brands: List<MapBrand>) {
    private val brandByCode: Map<String, MapBrand> = brands.associateBy { it.code }

    val codes: Set<String>
        get() = brandByCode.keys

    fun isEmpty(): Boolean = brands.isEmpty()

    /** 노출 브랜드의 부스인지 */
    fun covers(key: PhotoBoothKey): Boolean = key.platform in brandByCode

    fun nameOf(key: PhotoBoothKey): String = brandByCode.getValue(key.platform).name

    /** brandIds 가 null 이거나 비면 거르지 않는다 */
    fun narrowedTo(brandIds: List<Long>?): MapBrands =
        if (brandIds.isNullOrEmpty()) this else MapBrands(brands.filter { it.id in brandIds })
}
