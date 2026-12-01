package com.neki.admin.map.application

import com.neki.admin.map.api.PhotoBoothAdminDto
import com.neki.core.domain.vo.CountedPage
import com.neki.domain.map.dto.MapQuery
import com.neki.domain.map.repository.PhotoBoothRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 지도가 쓰는 지금 세대 포토부스(tb_photo_booth_enriched) 조회. Workflow 소유 테이블이라 읽기만 하고,
 * 도메인 규칙 없이 조회만 하므로 도메인 서비스를 두지 않고 리포지터리를 바로 쓴다.
 */
@Service
@Transactional(readOnly = true)
class AdminPhotoBoothFacade(private val photoBoothRepository: PhotoBoothRepository) {

    fun getPhotoBooths(query: MapQuery.GetPhotoBooths): PhotoBoothAdminDto.Response.GetPhotoBooths =
        PhotoBoothAdminDto.Response.GetPhotoBooths.of(
            CountedPage(
                items = photoBoothRepository.findAll(query),
                totalCount = photoBoothRepository.count(query),
                size = query.pagination.size,
            ),
        )
}
