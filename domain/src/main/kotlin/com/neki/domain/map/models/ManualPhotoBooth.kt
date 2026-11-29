package com.neki.domain.map.models

import com.neki.core.domain.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.DynamicUpdate
import org.hibernate.annotations.SQLRestriction
import org.locationtech.jts.geom.Point
import java.time.LocalDateTime

/**
 * 수집 경로에 없어 관리자가 직접 등록한 포토부스 (V35).
 * Workflow enrich 가 매 실행 살아있는 행을 읽어 tb_photo_booth_enriched 에 source_type = MANUAL, idx = manual-<id> 로 싣는다.
 * 그래서 지도·검색 반영은 저장 즉시가 아니라 다음 enrich·stores-sync 실행 뒤다.
 */
@Entity
@DynamicUpdate
@SQLRestriction("deleted_at IS NULL")
@Table(name = "TB_PHOTO_BOOTH_MANUAL")
class ManualPhotoBooth(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "brand_id", nullable = false)
    val brandId: Long,

    @Column(name = "branch_name", nullable = false, length = 255)
    var branchName: String,

    @Column(name = "address", nullable = false, length = 255)
    var address: String,

    @Column(name = "phone", nullable = true, length = 32)
    var phone: String? = null,

    @Column(name = "location", nullable = false, columnDefinition = "geometry(Point, 4326)")
    var location: Point,

    @Column(name = "deleted_at", nullable = true)
    var deletedAt: LocalDateTime? = null,
) : BaseTimeEntity() {
    // 조회하는 쪽(apps:admin)이 JTS 에 의존하지 않도록 좌표를 숫자로 내준다. 필드 접근이라 매핑되지 않는다
    val longitude: Double get() = location.x

    val latitude: Double get() = location.y

    /**
     * null 인 인자는 변경하지 않는다. phone 은 빈 문자열이면 지운다.
     * 브랜드는 원천 키(tb_brand.code, manual-<id>)의 일부라 바꾸지 않는다. 바꾸려면 삭제 후 다시 등록한다.
     */
    fun update(branchName: String?, address: String?, phone: String?, location: Point?) {
        branchName?.let { this.branchName = it }
        address?.let { this.address = it }
        phone?.let { this.phone = it.ifBlank { null } }
        location?.let { this.location = it }
    }

    fun softDelete() {
        deletedAt = LocalDateTime.now()
    }
}
