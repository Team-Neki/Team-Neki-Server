package com.neki.admin.map.application

import com.neki.admin.map.api.PhotoBoothAdminDto
import com.neki.admin.map.application.dto.AdminPhotoBoothQuery
import com.neki.core.domain.vo.CountedPage
import com.neki.domain.brand.models.Brand
import com.neki.domain.brand.service.BrandService
import com.neki.domain.map.dto.MapQuery
import com.neki.domain.map.models.PhotoBoothListItem
import com.neki.domain.map.repository.PhotoBoothRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 지도가 쓰는 지금 세대 포토부스(tb_photo_booth_enriched) 조회. Workflow 소유 테이블이라 읽기만 하고,
 * 도메인 규칙 없이 조회만 하므로 도메인 서비스를 두지 않고 리포지터리를 바로 쓴다.
 * 브랜드 정보는 brand 도메인에서 읽어 platform(= 브랜드 코드)으로 붙인다.
 */
@Service
@Transactional(readOnly = true)
class AdminPhotoBoothFacade(
    private val photoBoothRepository: PhotoBoothRepository,
    private val brandService: BrandService,
) {

    fun getPhotoBooths(query: AdminPhotoBoothQuery.GetPhotoBooths): PhotoBoothAdminDto.Response.GetPhotoBooths {
        val brandByCode: Map<String, Brand> = brandService.getAllBrands().associateBy { it.code }
        val brand: Brand? = brandByCode.values.find { it.id == query.brandId }

        // 없거나 삭제된 브랜드로 거르면 결과가 없다
        val page: CountedPage<PhotoBoothListItem> = if (query.brandId != null && brand == null) {
            CountedPage(items = emptyList(), totalCount = 0, size = query.pagination.size)
        } else {
            val boothQuery = MapQuery.GetPhotoBooths(brand?.code, query.keyword, query.sourceType, query.pagination)
            CountedPage(
                items = photoBoothRepository.findAll(boothQuery),
                totalCount = photoBoothRepository.count(boothQuery),
                size = query.pagination.size,
            )
        }

        return PhotoBoothAdminDto.Response.GetPhotoBooths.of(page, brandByCode)
    }
}
