package com.neki.admin.map.application

import com.neki.admin.map.api.ManualPhotoBoothAdminDto
import com.neki.core.domain.vo.CountedPage
import com.neki.domain.map.dto.ManualPhotoBoothCommand
import com.neki.domain.map.dto.ManualPhotoBoothQuery
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.map.service.BrandService
import com.neki.domain.map.service.ManualPhotoBoothService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class ManualPhotoBoothAdminFacade(
    private val manualPhotoBoothService: ManualPhotoBoothService,
    private val brandService: BrandService,
) {

    fun getManualPhotoBooths(
        query: ManualPhotoBoothQuery.GetManualPhotoBooths,
    ): ManualPhotoBoothAdminDto.Response.GetManualPhotoBooths {
        val page: CountedPage<ManualPhotoBooth> = manualPhotoBoothService.getManualPhotoBooths(query)
        return ManualPhotoBoothAdminDto.Response.GetManualPhotoBooths.of(page)
    }

    // FK 는 삭제된(soft delete) 브랜드도 받으므로 살아있는 브랜드인지 먼저 확인한다
    @Transactional
    fun addManualPhotoBooth(command: ManualPhotoBoothCommand.AddManualPhotoBooth) {
        brandService.getBrand(command.brandId)
        manualPhotoBoothService.addManualPhotoBooth(command)
    }

    @Transactional
    fun updateManualPhotoBooth(command: ManualPhotoBoothCommand.UpdateManualPhotoBooth) {
        command.brandId?.let { brandService.getBrand(it) }
        manualPhotoBoothService.updateManualPhotoBooth(command)
    }

    @Transactional
    fun deleteManualPhotoBooth(command: ManualPhotoBoothCommand.DeleteManualPhotoBooth) {
        manualPhotoBoothService.deleteManualPhotoBooth(command)
    }
}
