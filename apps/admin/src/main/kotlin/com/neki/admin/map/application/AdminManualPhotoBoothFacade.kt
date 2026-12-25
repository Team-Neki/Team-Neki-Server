package com.neki.admin.map.application

import com.neki.admin.map.api.ManualPhotoBoothAdminDto
import com.neki.core.domain.vo.CountedPage
import com.neki.domain.brand.service.BrandService
import com.neki.domain.map.dto.ManualPhotoBoothCommand
import com.neki.domain.map.dto.ManualPhotoBoothQuery
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.map.repository.PhotoBoothRepository
import com.neki.domain.map.service.ManualPhotoBoothService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class AdminManualPhotoBoothFacade(
    private val manualPhotoBoothService: ManualPhotoBoothService,
    private val brandService: BrandService,
    private val photoBoothRepository: PhotoBoothRepository,
) {

    // 지도 반영 여부는 페이지 단위로 한 번에 확인한다
    fun getManualPhotoBooths(
        query: ManualPhotoBoothQuery.GetManualPhotoBooths,
    ): ManualPhotoBoothAdminDto.Response.GetManualPhotoBooths {
        val page: CountedPage<ManualPhotoBooth> = manualPhotoBoothService.getManualPhotoBooths(query)
        val reflectedIds: Set<Long> = findReflectedIds(page.items)
        return ManualPhotoBoothAdminDto.Response.GetManualPhotoBooths.of(page, reflectedIds)
    }

    fun getManualPhotoBooth(manualPhotoBoothId: Long): ManualPhotoBoothAdminDto.Response.GetManualPhotoBooths.Item {
        val booth: ManualPhotoBooth = manualPhotoBoothService.getManualPhotoBooth(manualPhotoBoothId)
        val reflectedIds: Set<Long> = findReflectedIds(listOf(booth))
        return ManualPhotoBoothAdminDto.Response.GetManualPhotoBooths.Item.of(booth, manualPhotoBoothId in reflectedIds)
    }

    // FK 는 삭제된(soft delete) 브랜드도 받으므로 살아있는 브랜드인지 먼저 확인한다
    @Transactional
    fun addManualPhotoBooth(command: ManualPhotoBoothCommand.AddManualPhotoBooth) {
        brandService.getBrand(command.brandId)
        manualPhotoBoothService.addManualPhotoBooth(command)
    }

    @Transactional
    fun updateManualPhotoBooth(command: ManualPhotoBoothCommand.UpdateManualPhotoBooth) {
        manualPhotoBoothService.updateManualPhotoBooth(command)
    }

    @Transactional
    fun deleteManualPhotoBooth(command: ManualPhotoBoothCommand.DeleteManualPhotoBooth) {
        manualPhotoBoothService.deleteManualPhotoBooth(command)
    }

    private fun findReflectedIds(booths: List<ManualPhotoBooth>): Set<Long> =
        photoBoothRepository.findReflectedManualPhotoBoothIds(booths, brandService.getVisibleBrands().map { it.code })
}
