package com.neki.domain.map.service

import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.CountedPage
import com.neki.core.exception.BusinessException
import com.neki.domain.map.dto.ManualPhotoBoothCommand
import com.neki.domain.map.dto.ManualPhotoBoothQuery
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.map.repository.ManualPhotoBoothRepository
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Point
import org.locationtech.jts.geom.PrecisionModel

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

    fun addManualPhotoBooth(command: ManualPhotoBoothCommand.AddManualPhotoBooth): ManualPhotoBooth {
        return manualPhotoBoothRepository.save(
            ManualPhotoBooth(
                brandId = command.brandId,
                branchName = command.branchName,
                address = command.address,
                phone = command.phone?.ifBlank { null },
                location = koreaPoint(command.longitude, command.latitude),
            ),
        )
    }

    fun updateManualPhotoBooth(command: ManualPhotoBoothCommand.UpdateManualPhotoBooth) {
        if (command.hasNoChanges || command.hasPartialCoordinate) {
            throw BusinessException(ResultCode.INVALID_PARAMETER)
        }
        val booth: ManualPhotoBooth = getManualPhotoBooth(command.manualPhotoBoothId)
        val location: Point? = if (command.longitude != null && command.latitude != null) {
            koreaPoint(command.longitude, command.latitude)
        } else {
            null
        }
        booth.update(command.branchName, command.address, command.phone, location)
    }

    fun deleteManualPhotoBooth(command: ManualPhotoBoothCommand.DeleteManualPhotoBooth) {
        getManualPhotoBooth(command.manualPhotoBoothId).softDelete()
    }

    // enrich 는 이 좌표를 그대로 지도에 싣고 법정동을 못 붙이면 지역 검색에서 조용히 뺀다. 저장 전에 한국 범위로 막는다
    // 경도·위도 뒤바꿈, 자릿수 오타(e.g. 12.70276), 0, 0 이 여기서 걸린다
    private fun koreaPoint(longitude: Double, latitude: Double): Point {
        if (longitude !in KOREA_LONGITUDE || latitude !in KOREA_LATITUDE) {
            throw BusinessException(ResultCode.INVALID_PARAMETER)
        }
        return geometryFactory.createPoint(Coordinate(longitude, latitude))
    }

    private fun getManualPhotoBooth(id: Long): ManualPhotoBooth =
        manualPhotoBoothRepository.findById(id) ?: throw BusinessException(ResultCode.NOT_FOUND)

    companion object {
        private val geometryFactory = GeometryFactory(PrecisionModel(), 4326)

        // 경도 백령도~독도, 위도 마라도~DMZ
        private val KOREA_LONGITUDE = 124.5..132.0
        private val KOREA_LATITUDE = 33.0..38.6
    }
}
