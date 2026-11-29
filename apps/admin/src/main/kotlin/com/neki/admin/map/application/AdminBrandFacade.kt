package com.neki.admin.map.application

import com.neki.admin.map.api.BrandAdminDto
import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.CountedPage
import com.neki.core.exception.BusinessException
import com.neki.domain.map.dto.BrandCommand
import com.neki.domain.map.dto.BrandQuery
import com.neki.domain.map.models.Brand
import com.neki.domain.map.repository.BrandReferenceRepository
import com.neki.domain.map.service.BrandService
import com.neki.domain.media.dto.MediaCommand
import com.neki.domain.media.dto.MediaQuery
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.service.MediaService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * fileName       : AdminBrandFacade
 * author         : koo
 * date           : 2026. 8. 8. 오후 5:56
 * description    :
 */
@Service
@Transactional(readOnly = true)
class AdminBrandFacade(
    private val brandService: BrandService,
    private val brandReferenceRepository: BrandReferenceRepository,
    private val mediaService: MediaService,
) {

    fun getBrands(query: BrandQuery.GetBrands): BrandAdminDto.Response.GetBrands {
        val brands: CountedPage<Brand> = brandService.getBrands(query)
        val storageKeys: Map<Long, String> = mediaService.getActiveStorageKeys(
            MediaQuery.GetMediaMetadataList(ownerId = null, mediaIds = brands.items.mapNotNull { it.mediaId }),
        )
        return BrandAdminDto.Response.GetBrands.of(brands, storageKeys)
    }

    fun searchBrands(query: BrandQuery.SearchBrands): BrandAdminDto.Response.GetBrands {
        val brands: CountedPage<Brand> = brandService.searchBrands(query)
        val storageKeys: Map<Long, String> = mediaService.getActiveStorageKeys(
            MediaQuery.GetMediaMetadataList(ownerId = null, mediaIds = brands.items.mapNotNull { it.mediaId }),
        )
        return BrandAdminDto.Response.GetBrands.of(brands, storageKeys)
    }

    @Transactional
    fun updateBrand(command: BrandCommand.UpdateBrand) {
        // 기존 로고는 관리자 업로드 표시(admin_managed)가 없으므로, 로고를 바꿀 때만 새 미디어를 검증한다
        val previousMediaId: Long? = brandService.getBrand(command.brandId).mediaId
        brandService.updateBrand(command)
        command.mediaId?.takeIf { it != previousMediaId }?.let {
            mediaService.confirmAdminUploads(MediaCommand.ConfirmAdminUploads(listOf(it), MediaType.LOGO))
        }
    }

    @Transactional
    fun deleteBrand(command: BrandCommand.DeleteBrand) {
        val brand: Brand = brandService.getBrand(command.brandId)
        if (brandReferenceRepository.isReferenced(brand)) {
            throw BusinessException(ResultCode.BRAND_IN_USE)
        }
        brandService.deleteBrand(command)
    }

    @Transactional
    fun addBrand(command: BrandCommand.AddBrand) {
        brandService.addBrand(command)
        mediaService.confirmAdminUploads(MediaCommand.ConfirmAdminUploads(listOf(command.mediaId), MediaType.LOGO))
    }
}
