package com.neki.domain.map.models

import jakarta.persistence.Column
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import org.locationtech.jts.geom.Point
import java.time.LocalDateTime

/**
 * fileName       : EnrichedPhotoBooth
 * author         : darren
 * date           : 2026. 10. 13.
 * description    : 지도 V2 가 읽는 포토부스. Workflow 가 소유하는 tb_photo_booth_enriched 의 읽기 전용 매핑이다.
 *   search 도메인의 PhotoBoothEnriched 와 같은 테이블이지만 도메인 격리를 위해 map 이 따로 매핑하고, 계약 7열 중 지도에 필요한 열만 안다.
 *   그 밖에 어드민 전체 부스 목록이 보는 source_type 을 안다.
 */
@Entity
@Immutable
@Table(name = "tb_photo_booth_enriched")
class EnrichedPhotoBooth(
    @EmbeddedId
    val key: PhotoBoothKey,

    /** 수집한 지점명 원문 (브랜드명 접두 포함, 예: 포토이즘 강남점) */
    @Column(name = "name", nullable = false)
    val name: String,

    @Column(name = "address")
    val address: String?,

    /** 좌표를 얻지 못한 지점은 null 이고 지도에 나오지 않는다 */
    @Column(name = "location", columnDefinition = "geometry(Point, 4326)")
    val location: Point?,

    // 운영 열은 NOT NULL 이지만 이 열을 모르는 PhotoBoothEnriched 가 H2 테스트에서 행을 넣으므로 DDL 은 nullable 로 둔다
    @Enumerated(EnumType.STRING)
    @Column(name = "source_type")
    val sourceType: PhotoBoothSourceType,

    // 관리자 등록 지점은 Workflow 가 TB_PHOTO_BOOTH_MANUAL.updated_at 을 그대로 싣는다 (Workflow region.from_manual).
    // 마지막 수정이 지도에 실렸는지 이 값으로 가린다. 운영 열은 NOT NULL 이지만 source_type 과 같은 이유로 nullable 로 둔다
    @Column(name = "collected_at")
    val collectedAt: LocalDateTime?,
)

/**
 * enriched 행의 출처. 지점 마스터(tb_photo_booth_location.source_type)와 같은 어휘다
 */
enum class PhotoBoothSourceType {
    /** 수집 사이트에서 모은 지점 */
    COLLECTED,

    /** 관리자 등록 지점(TB_PHOTO_BOOTH_MANUAL). idx 는 manual-<id> 다 */
    MANUAL,
}
