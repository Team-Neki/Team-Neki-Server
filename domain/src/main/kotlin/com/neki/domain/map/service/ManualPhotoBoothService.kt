package com.neki.domain.map.service

import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.CountedPage
import com.neki.core.exception.BusinessException
import com.neki.domain.map.dto.ManualPhotoBoothCommand
import com.neki.domain.map.dto.ManualPhotoBoothQuery
import com.neki.domain.map.models.GeoPoint
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.map.repository.ManualPhotoBoothRepository
import org.locationtech.jts.geom.Point

/**
 * 관리자 수동 등록 지점. apps:admin 만 쓰므로 @Component 를 붙이지 않고 admin 이 빈으로 등록한다.
 * (apps:api 는 com.neki 전체를 스캔하는데 이 리포지터리의 구현이 없다)
 */
class ManualPhotoBoothService(private val manualPhotoBoothRepository: ManualPhotoBoothRepository) {

    fun getManualPhotoBooths(query: ManualPhotoBoothQuery.GetManualPhotoBooths): CountedPage<ManualPhotoBooth> =
        CountedPage(
            items = manualPhotoBoothRepository.findAll(query),
            totalCount = manualPhotoBoothRepository.count(query),
            size = query.pagination.size,
        )

    fun addManualPhotoBooth(command: ManualPhotoBoothCommand.AddManualPhotoBooth): ManualPhotoBooth =
        manualPhotoBoothRepository.save(
            ManualPhotoBooth(
                brandId = command.brandId,
                branchName = command.branchName,
                address = command.address,
                phone = command.phone,
                location = GeoPoint.of(command.longitude, command.latitude).point,
            ),
        )

    fun updateManualPhotoBooth(command: ManualPhotoBoothCommand.UpdateManualPhotoBooth) {
        if (command.hasNoChanges || command.hasPartialCoordinate) {
            throw BusinessException(ResultCode.INVALID_PARAMETER)
        }
        val booth: ManualPhotoBooth = getManualPhotoBooth(command.manualPhotoBoothId)
        val location: Point? = if (command.longitude != null && command.latitude != null) {
            GeoPoint.of(command.longitude, command.latitude).point
        } else {
            null
        }
        booth.update(command.brandId, command.branchName, command.address, command.phone, location)
    }

    fun deleteManualPhotoBooth(command: ManualPhotoBoothCommand.DeleteManualPhotoBooth) {
        getManualPhotoBooth(command.manualPhotoBoothId).softDelete()
    }

    private fun getManualPhotoBooth(id: Long): ManualPhotoBooth =
        manualPhotoBoothRepository.findById(id) ?: throw BusinessException(ResultCode.NOT_FOUND)
}
