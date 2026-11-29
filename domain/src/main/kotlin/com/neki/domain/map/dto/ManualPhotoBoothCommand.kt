package com.neki.domain.map.dto

/**
 * 관리자 수동 등록 지점 명령. 좌표는 경도·위도를 함께 다룬다.
 */
object ManualPhotoBoothCommand {
    data class AddManualPhotoBooth(
        val brandId: Long,
        val branchName: String,
        val address: String,
        val phone: String?,
        val longitude: Double,
        val latitude: Double,
    )

    /**
     * manualPhotoBoothId 를 뺀 나머지는 null 이면 변경하지 않는다. 좌표는 경도·위도를 함께 보내야 바뀐다.
     * phone 은 빈 문자열이면 지운다.
     * 브랜드는 바꿀 수 없다. enrich 가 (tb_brand.code, manual-<id>) 를 원천 키로 쓰므로 바꾸면 즐겨찾기·지점 마스터와 어긋난다.
     */
    data class UpdateManualPhotoBooth(
        val manualPhotoBoothId: Long,
        val branchName: String?,
        val address: String?,
        val phone: String?,
        val longitude: Double?,
        val latitude: Double?,
    ) {
        val hasNoChanges: Boolean
            get() = listOf(branchName, address, phone, longitude, latitude).all { it == null }

        val hasPartialCoordinate: Boolean
            get() = (longitude == null) != (latitude == null)
    }

    data class DeleteManualPhotoBooth(val manualPhotoBoothId: Long)
}
