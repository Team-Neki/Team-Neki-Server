package com.neki.domain.map.repository

import com.neki.domain.map.dto.MapQuery
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.map.models.MapBrands
import com.neki.domain.map.models.PhotoBoothKey
import com.neki.domain.map.models.PhotoBoothListItem
import com.neki.domain.map.models.PhotoBoothView
import com.neki.domain.map.models.PhotoBoothWithDistance
import org.locationtech.jts.geom.Coordinate

/**
 * fileName       : PhotoBoothRepository
 * author         : darren
 * date           : 2026. 10. 13.
 * description    : 지금 세대 포토부스(tb_photo_booth_enriched) 읽기. 지도 V2 와 검색이 쓴다.
 *   브랜드가 붙는 조회는 platform 과 같은 code 의 살아있는 브랜드가 있고 좌표가 있는 부스만 돌려준다
 */
interface PhotoBoothRepository {

    /** 지금 세대에 있고 좌표가 있는 부스인지. 브랜드 노출 여부는 보지 않는다 */
    fun existsByKey(key: PhotoBoothKey): Boolean

    /** keys 중 지금 세대에 있는 키. 브랜드 노출 여부는 보지 않는다 */
    fun findExistingKeys(keys: Collection<PhotoBoothKey>): Set<PhotoBoothKey>

    /** 아래 세 조회는 brands 의 부스 중 좌표가 있는 것만 브랜드 이름을 붙여 돌려준다 */
    fun findByKeys(keys: Collection<PhotoBoothKey>, brands: MapBrands): List<PhotoBoothView>

    fun listPolygonPhotoBooths(coordinates: List<Coordinate>, brands: MapBrands): List<PhotoBoothView>

    fun listPointPhotoBooths(
        coordinate: Coordinate,
        radiusInMeters: Int,
        brands: MapBrands,
    ): List<PhotoBoothWithDistance>

    /** 어드민 전체 부스 목록. 위 조회와 달리 좌표·브랜드로 거르지 않는다 */
    fun findAll(query: MapQuery.GetPhotoBooths): List<PhotoBoothListItem>

    fun count(query: MapQuery.GetPhotoBooths): Long

    /**
     * booths 중 지금 지도에 마지막 수정 내용대로 나오는 id. enriched 에 MANUAL·manual-<id> 로 실렸고 실린 내용이 마지막 수정 이후이며,
     * visiblePlatforms(노출 브랜드의 코드)에 들고 좌표가 있어야 한다
     */
    fun findReflectedManualPhotoBoothIds(
        booths: Collection<ManualPhotoBooth>,
        visiblePlatforms: Collection<String>,
    ): Set<Long>
}
