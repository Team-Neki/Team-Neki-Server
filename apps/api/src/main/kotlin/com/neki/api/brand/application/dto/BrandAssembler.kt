package com.neki.api.brand.application.dto

import com.neki.domain.brand.models.Brand
import com.neki.domain.brand.models.MediaMetadata

/**
 * fileName       : BrandAssembler
 * author         : koo
 * date           : 2026. 8. 4.
 * description    : 브랜드에 로고 media를 붙여 응답 항목으로 조립한다.
 */
object BrandAssembler {

    /**
     * 로고 media가 아직 없는 브랜드는 logoStorageKey 없이 반환한다.
     */
    fun toBrandsWithLogo(brands: List<Brand>, medias: List<MediaMetadata>): List<BrandResult.GetBrandWithLogo> {
        val mediaByMediaId: Map<Long, MediaMetadata> = medias.associateBy { it.mediaId }

        return brands.map { brand ->
            BrandResult.GetBrandWithLogo(
                id = brand.id!!,
                name = brand.name,
                code = brand.code,
                logoStorageKey = brand.mediaId?.let { mediaByMediaId[it]?.storageKey },
            )
        }
    }
}
