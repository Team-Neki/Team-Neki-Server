package com.neki.api.map.api.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull

/**
 * fileName       : MapRequest
 * author         : koo
 * date           : 2026. 7. 21.
 * description    : Map 관련 요청 DTO
 */
object MapRequest {
    @Schema(
        name = "GetPolygonLocationRequest",
        description = "다각형 영역 내 포토부스 조회 요청",
        example = """
            {
                "coordinates": [
                    {"longitude": 127.019128, "latitude": 37.502456},
                    {"longitude": 127.035359, "latitude": 37.502853},
                    {"longitude": 127.035663, "latitude": 37.494395},
                    {"longitude": 127.023675, "latitude": 37.494257},
                    {"longitude": 127.019128, "latitude": 37.502456}
                ],
                "brandIds": [],
                "userLocation": {"longitude": 127.0276, "latitude": 37.4979}
            }
        """,
    )
    data class GetPolygonLocation(
        @field:Schema(description = "다각형을 구성하는 좌표 리스트. 첫 좌표와 마지막 좌표가 동일해야 합니다.")
        @field:NotEmpty
        @field:Valid
        val coordinates: List<Coordinate>,

        @field:Schema(description = "브랜드 ID 리스트 (nullable [] 이면 모든 브랜드)", example = "[1, 2, 3]")
        val brandIds: List<Long>? = null,

        @field:Schema(description = "사용자 현재 위치 (선택). 주면 가까운 순으로 정렬하고 distance 를 채웁니다")
        @field:Valid
        val userLocation: UserLocation? = null,
    ) {
        data class UserLocation(
            @field:Schema(description = "경도", example = "127.0276")
            @field:NotNull(message = "userLocation.longitude는 필수값입니다.")
            val longitude: Double?,

            @field:Schema(description = "위도", example = "37.4979")
            @field:NotNull(message = "userLocation.latitude는 필수값입니다.")
            val latitude: Double?,
        )

        data class Coordinate(
            @field:Schema(description = "경도", example = "127.019128")
            @field:NotNull(message = "longitude은 필수값입니다.")
            var longitude: Double?,

            @field:Schema(description = "위도", example = "37.502456")
            @field:NotNull(message = "latitude은 필수값입니다.")
            var latitude: Double?,
        )
    }

    @Schema(name = "GetPointLocationRequest")
    data class GetPointLocation(
        @field:Schema(description = "기준점 경도", example = "127.0276")
        val longitude: Double? = null,

        @field:Schema(description = "기준점 위도", example = "37.4979")
        val latitude: Double? = null,

        @field:Schema(description = "검색 반경 (미터 단위)", example = "1000", defaultValue = "1000")
        @field:Min(100)
        @field:Max(50000)
        val radiusInMeters: Int = 1000,

        @field:Schema(description = "브랜드 ID 리스트 (nullable [] 이면 모든 브랜드) ", example = "[1, 2, 3]")
        val brandIds: List<Long>? = null,
    )

    @Schema(name = "UpdateMapFavoriteRequest")
    data class UpdateMapFavorite(
        @field:Schema(description = "변경하고자 하는 즐겨찾기 상태", example = "true")
        @field:NotNull(message = "favorite은 필수값입니다.")
        val favorite: Boolean?,
    )

    @Schema(name = "UpdateBrandOrderRequest")
    data class UpdateBrandOrder(
        @field:Schema(
            description = "정렬할 브랜드 ID 리스트. 보여주고자 하는 순서대로 전달합니다.",
            example = "[3, 1, 2]",
        )
        @field:NotEmpty(message = "brandIds는 필수값입니다.")
        val brandIds: List<Long>,
    )
}
