package com.neki.domain.map.infra.persist.jpa

import com.neki.domain.map.dto.MapQuery
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.map.models.MapBrands
import com.neki.domain.map.models.PhotoBoothKey
import com.neki.domain.map.models.PhotoBoothListItem
import com.neki.domain.map.models.PhotoBoothSourceType
import com.neki.domain.map.models.PhotoBoothView
import com.neki.domain.map.models.PhotoBoothWithDistance
import com.neki.domain.map.models.QEnrichedPhotoBooth.enrichedPhotoBooth
import com.querydsl.core.BooleanBuilder
import com.querydsl.core.Tuple
import com.querydsl.core.types.dsl.Expressions
import com.querydsl.core.types.dsl.Wildcard
import com.querydsl.jpa.impl.JPAQuery
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.EntityManager
import jakarta.persistence.Query
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Point
import org.locationtech.jts.io.WKTReader
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import kotlin.math.cos

/**
 * fileName       : PhotoBoothQueryRepository
 * author         : darren
 * date           : 2026. 10. 13.
 * description    : 포토부스(tb_photo_booth_enriched) QueryDSL Repository.
 *   브랜드는 brand 도메인 소유라 JOIN 하지 않는다. 호출하는 쪽이 넘긴 노출 브랜드의 code 로 platform 을 거르고(V38) 이름을 붙인다.
 *   노출 브랜드가 아니거나 좌표가 없는 부스는 지도에 내리지 않는다
 */
@Repository
class PhotoBoothQueryRepository(private val queryFactory: JPAQueryFactory, private val entityManager: EntityManager) {

    /** 지금 세대에 있고 좌표가 있는 부스인지. 노출 브랜드인지는 호출하는 쪽이 확인한다 */
    fun existsByKey(key: PhotoBoothKey): Boolean = queryFactory
        .selectOne()
        .from(enrichedPhotoBooth)
        .where(enrichedPhotoBooth.key.eq(key), enrichedPhotoBooth.location.isNotNull)
        .fetchFirst() != null

    fun findExistingKeys(keys: Collection<PhotoBoothKey>): Set<PhotoBoothKey> {
        if (keys.isEmpty()) return emptySet()

        return queryFactory
            .select(enrichedPhotoBooth.key)
            .from(enrichedPhotoBooth)
            .where(anyKey(keys))
            .fetch()
            .toSet()
    }

    fun findByKeys(keys: Collection<PhotoBoothKey>, brands: MapBrands): List<PhotoBoothView> {
        val visibleKeys: List<PhotoBoothKey> = keys.filter { brands.covers(it) }
        if (visibleKeys.isEmpty()) return emptyList()

        return selectPhotoBooths()
            .where(anyKey(visibleKeys))
            .fetch()
            .map { toPhotoBoothView(it, brands) }
    }

    /**
     * 다각형 내부의 포토부스 조회
     * @param coordinates 다각형을 구성하는 좌표 리스트 (경도, 위도)
     * @param brands 이 브랜드의 부스만 조회한다
     */
    fun findByPolygon(coordinates: List<Coordinate>, brands: MapBrands): List<PhotoBoothView> {
        if (brands.isEmpty()) return emptyList()

        // LINESTRING 생성을 위한 좌표 문자열 생성
        val lineString: String = coordinates.joinToString(", ") { "${it.x} ${it.y}" }

        return selectPhotoBooths()
            .where(
                Expressions.booleanTemplate(
                    "ST_Contains(ST_MakePolygon(ST_GeomFromText('LINESTRING($lineString)', 4326)), {0}) = true",
                    enrichedPhotoBooth.location,
                ),
                enrichedPhotoBooth.key.platform.`in`(brands.codes),
            )
            .fetch()
            .map { toPhotoBoothView(it, brands) }
    }

    /**
     * geography 문법이 Hibernate/QueryDSL 에서 파싱 불가라 Native Query 로 작성 (V1 PhotoBoothLocationQueryRepository 와 같은 방식)
     * 특정 좌표 기준 거리순 포토부스 조회.
     * `location::geography` 조건은 geometry GIST 인덱스(Workflow 가 세대마다 건다, BACKEND-250)를 못 타서
     * 반경을 덮는 bbox(`&&`)로 먼저 거른 뒤 ST_DWithin 으로 정확히 자른다
     */
    fun findByDistanceFromPoint(
        coordinate: Coordinate,
        radiusInMeters: Int,
        brands: MapBrands,
    ): List<PhotoBoothWithDistance> {
        if (brands.isEmpty()) return emptyList()

        val sql = """
            SELECT
                e.platform,
                e.idx,
                e.name,
                e.address,
                ST_AsText(e.location) AS location_wkt,
                CAST(ST_Distance(
                    e.location::geography,
                    ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography
                ) AS integer) AS distance_meters
            FROM tb_photo_booth_enriched e
            WHERE e.location IS NOT NULL
              AND e.platform IN (:platforms)
              AND e.location && ST_Expand(ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326), :radiusInDegrees)
              AND ST_DWithin(
                e.location::geography,
                ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography,
                :radiusInMeters
              )
            ORDER BY distance_meters
        """.trimIndent()

        val query: Query = entityManager.createNativeQuery(sql)
            .setParameter("longitude", coordinate.x)
            .setParameter("latitude", coordinate.y)
            .setParameter("radiusInMeters", radiusInMeters)
            .setParameter("radiusInDegrees", radiusInDegrees(coordinate.y, radiusInMeters))
            .setParameter("platforms", brands.codes)

        @Suppress("UNCHECKED_CAST")
        val results = query.resultList as List<Array<Any?>>

        val wktReader = WKTReader()

        return results.map { row ->
            val key = PhotoBoothKey(platform = row[0] as String, idx = row[1] as String)
            PhotoBoothWithDistance(
                key = key,
                brandName = brands.nameOf(key),
                branchName = row[2] as String,
                address = row[3] as String?,
                location = wktReader.read(row[4] as String) as Point,
                distance = (row[5] as Number).toInt(),
            )
        }
    }

    // ponytail: offset 페이지네이션이라 요청마다 조건에 맞는 행 전체를 정렬한다. 느려지면 (name, platform, idx) 키셋으로 바꾼다
    /**
     * 어드민 전체 부스 목록. 지도와 달리 브랜드·좌표로 거르지 않는다.
     * 지점명·platform·idx 순 고정이고 전체 건수를 따로 세므로 hasNext 판단용 초과 조회가 필요 없다
     */
    fun findAll(query: MapQuery.GetPhotoBooths): List<PhotoBoothListItem> = queryFactory
        .select(
            enrichedPhotoBooth.key.platform,
            enrichedPhotoBooth.key.idx,
            enrichedPhotoBooth.name,
            enrichedPhotoBooth.address,
            enrichedPhotoBooth.location,
            enrichedPhotoBooth.sourceType,
        )
        .fromAll(query)
        .orderBy(enrichedPhotoBooth.name.asc(), enrichedPhotoBooth.key.platform.asc(), enrichedPhotoBooth.key.idx.asc())
        .offset(query.pagination.offset.toLong())
        .limit(query.pagination.size.toLong())
        .fetch()
        .map { row ->
            val location: Point? = row.get(enrichedPhotoBooth.location)
            PhotoBoothListItem(
                key = PhotoBoothKey(
                    platform = row.get(enrichedPhotoBooth.key.platform)!!,
                    idx = row.get(enrichedPhotoBooth.key.idx)!!,
                ),
                name = row.get(enrichedPhotoBooth.name)!!,
                address = row.get(enrichedPhotoBooth.address),
                longitude = location?.x,
                latitude = location?.y,
                sourceType = row.get(enrichedPhotoBooth.sourceType)!!,
            )
        }

    fun count(query: MapQuery.GetPhotoBooths): Long = queryFactory
        .select(Wildcard.count)
        .fromAll(query)
        .fetchOne() ?: 0L

    /**
     * 지금 지도에 마지막 수정 내용대로 나오는 관리자 등록 지점의 id.
     * enriched 에 MANUAL·manual-<id> 로 실렸고, 실린 collected_at(= 적재 때의 updated_at)이 마지막 수정 이후이며,
     * 지도 조회(selectPhotoBooths)와 같이 노출 브랜드(visiblePlatforms)이고 좌표가 있어야 한다
     */
    fun findReflectedManualPhotoBoothIds(
        booths: Collection<ManualPhotoBooth>,
        visiblePlatforms: Collection<String>,
    ): Set<Long> {
        if (booths.isEmpty() || visiblePlatforms.isEmpty()) return emptySet()

        val collectedAtById: Map<Long, LocalDateTime?> = queryFactory
            .select(enrichedPhotoBooth.key.idx, enrichedPhotoBooth.collectedAt)
            .from(enrichedPhotoBooth)
            .where(
                enrichedPhotoBooth.key.platform.`in`(visiblePlatforms),
                enrichedPhotoBooth.sourceType.eq(PhotoBoothSourceType.MANUAL),
                enrichedPhotoBooth.key.idx.`in`(booths.map { PhotoBoothKey.manualIdx(it.id!!) }),
                enrichedPhotoBooth.location.isNotNull,
            )
            .fetch()
            .mapNotNull { row ->
                PhotoBoothKey.manualPhotoBoothIdOf(row.get(enrichedPhotoBooth.key.idx)!!)
                    ?.let { it to row.get(enrichedPhotoBooth.collectedAt) }
            }
            .toMap()

        return booths
            .filter { booth ->
                val collectedAt: LocalDateTime = collectedAtById[booth.id] ?: return@filter false
                !collectedAt.isBefore(booth.updatedAt!!)
            }
            .map { it.id!! }
            .toSet()
    }

    private fun <T> JPAQuery<T>.fromAll(query: MapQuery.GetPhotoBooths): JPAQuery<T> = this
        .from(enrichedPhotoBooth)
        .where(
            query.platform?.let { enrichedPhotoBooth.key.platform.eq(it) },
            query.keyword?.let { enrichedPhotoBooth.name.containsIgnoreCase(it) },
            query.sourceType?.let { enrichedPhotoBooth.sourceType.eq(it) },
        )

    /** 반경을 넉넉히 덮는 위경도 차. 경도 1도의 길이가 위도에 따라 줄어 cos 로 나누고, 구면·타원체 차이를 덮으려 10% 더한다 */
    private fun radiusInDegrees(latitude: Double, radiusInMeters: Int): Double =
        radiusInMeters / (METERS_PER_DEGREE * cos(Math.toRadians(latitude))) * BBOX_MARGIN

    private fun selectPhotoBooths(): JPAQuery<Tuple> = queryFactory
        .select(
            enrichedPhotoBooth.key.platform,
            enrichedPhotoBooth.key.idx,
            enrichedPhotoBooth.name,
            enrichedPhotoBooth.address,
            enrichedPhotoBooth.location,
        )
        .from(enrichedPhotoBooth)
        .where(enrichedPhotoBooth.location.isNotNull)

    private fun toPhotoBoothView(row: Tuple, brands: MapBrands): PhotoBoothView {
        val key = PhotoBoothKey(
            platform = row.get(enrichedPhotoBooth.key.platform)!!,
            idx = row.get(enrichedPhotoBooth.key.idx)!!,
        )
        return PhotoBoothView(
            key = key,
            brandName = brands.nameOf(key),
            branchName = row.get(enrichedPhotoBooth.name)!!,
            address = row.get(enrichedPhotoBooth.address),
            location = row.get(enrichedPhotoBooth.location)!!,
        )
    }

    /**
     * 키 (platform, idx) 중 하나와 같은 부스. platform 은 브랜드 수만큼이라 platform 별 IN 을 OR 로 잇는다.
     * enriched 의 (platform, idx) 유니크 인덱스를 탄다.
     */
    private fun anyKey(keys: Collection<PhotoBoothKey>): BooleanBuilder {
        val condition = BooleanBuilder()
        keys.groupBy({ it.platform }, { it.idx }).forEach { (platform, idxs) ->
            condition.or(enrichedPhotoBooth.key.platform.eq(platform).and(enrichedPhotoBooth.key.idx.`in`(idxs)))
        }
        return condition
    }

    companion object {
        /** 위도 1도의 길이(m) */
        private const val METERS_PER_DEGREE: Double = 111_320.0
        private const val BBOX_MARGIN: Double = 1.1
    }
}
