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
     */
    data class UpdateManualPhotoBooth(
        val manualPhotoBoothId: Long,
        val brandId: Long?,
        val branchName: String?,
        val address: String?,
        val phone: String?,
        val longitude: Double?,
        val latitude: Double?,
    ) {
        val hasNoChanges: Boolean
            get() = listOf(brandId, branchName, address, phone, longitude, latitude).all { it == null }

        val hasPartialCoordinate: Boolean
            get() = (longitude == null) != (latitude == null)
    }

    data class DeleteManualPhotoBooth(val manualPhotoBoothId: Long)
}
