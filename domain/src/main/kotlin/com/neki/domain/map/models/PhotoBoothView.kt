package com.neki.domain.map.models

import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Point
import java.time.LocalDateTime
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * fileName       : PhotoBoothView
 * author         : darren
 * date           : 2026. 10. 13.
 * description    : 브랜드명을 붙인 포토부스(enriched) 조회 결과. 지도 V2 가 쓴다
 */
data class PhotoBoothView(
    val key: PhotoBoothKey,
    val brandName: String,
    val branchName: String,
    val address: String?,
    val location: Point,
) {
    /**
     * coordinate(경도 x, 위도 y)에서 이 부스까지의 거리(m). 검색 API 의 사용자 거리(search UserLocation)와 같은
     * haversine(반지름 6,371km 구)이다. 도메인 간 import 를 피하려고 따로 둔다
     */
    fun distanceFrom(coordinate: Coordinate): Int {
        val deltaLat: Double = Math.toRadians(location.y - coordinate.y)
        val deltaLon: Double = Math.toRadians(location.x - coordinate.x)
        val a: Double = sin(deltaLat / 2).pow(2) +
            cos(Math.toRadians(coordinate.y)) * cos(Math.toRadians(location.y)) * sin(deltaLon / 2).pow(2)
        return (2 * EARTH_RADIUS_METERS * asin(sqrt(a))).roundToInt()
    }

    companion object {
        private const val EARTH_RADIUS_METERS = 6_371_000.0
    }
}

/**
 * 기준 좌표로부터의 거리(m)를 함께 담은 포토부스(enriched) 조회 결과
 */
data class PhotoBoothWithDistance(
    val key: PhotoBoothKey,
    val brandName: String,
    val branchName: String,
    val address: String?,
    val location: Point,
    val distance: Int,
)

/**
 * 어드민 전체 부스 목록 한 줄. 살아있는 브랜드가 없으면 brandId·brandName 은 null 이고 exposedOnMap 은 false 다.
 * 좌표는 apps:admin 이 JTS 에 의존하지 않도록 숫자로 담는다
 */
data class PhotoBoothListItem(
    val key: PhotoBoothKey,
    val brandId: Long?,
    val brandName: String?,
    val name: String,
    val address: String?,
    val longitude: Double?,
    val latitude: Double?,
    val sourceType: PhotoBoothSourceType,
    val exposedOnMap: Boolean,
) {
    /** 관리자 등록 지점이면 idx(manual-<id>)의 id */
    val manualPhotoBoothId: Long?
        get() = if (sourceType == PhotoBoothSourceType.MANUAL) PhotoBoothKey.manualPhotoBoothIdOf(key.idx) else null
}

/**
 * 즐겨찾기한 부스와 즐겨찾기한 시각. 최근 즐겨찾기한 순서를 정하는 데 쓴다
 */
data class FavoritedPhotoBooth(val key: PhotoBoothKey, val favoritedAt: LocalDateTime)
