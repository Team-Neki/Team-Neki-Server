package com.neki.domain.collaboration.models

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * fileName       : Collaboration
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Workflow 가 수집해 쓰는 tb_collaboration 의 읽기 전용 매핑. 노출 규칙은 기획 "8-2 · 콜라보 프레임" 을 따른다
 */
@Entity
@Immutable
@Table(name = "tb_collaboration")
class Collaboration(
    @Id
    val id: Long,

    @Column(name = "brand_id", nullable = false)
    val brandId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    val sourceType: CollaborationSourceType,

    @Column(name = "source_url", nullable = false, length = 500)
    val sourceUrl: String,

    @Column(name = "title", length = 255)
    private val title: String?,

    @Column(name = "excerpt", columnDefinition = "TEXT")
    private val excerpt: String?,

    @Column(name = "start_on")
    private val startOn: LocalDate?,

    @Column(name = "end_on")
    private val endOn: LocalDate?,

    /** 원문 게시일. 확인하지 못하면 null */
    @Column(name = "published_on")
    val publishedOn: LocalDate?,

    /** 처음 수집한 시각 (KST) */
    @Column(name = "first_observed_at", nullable = false)
    private val firstObservedAt: LocalDateTime,

    /** 처음 앱에 반영한 시각 (KST) */
    @Column(name = "created_at", nullable = false)
    private val createdAt: LocalDateTime,

    @Column(name = "admin_hidden", nullable = false)
    private val adminHidden: Boolean = false,

    @Column(name = "admin_title", length = 255)
    private val adminTitle: String? = null,

    @Column(name = "admin_excerpt", columnDefinition = "TEXT")
    private val adminExcerpt: String? = null,

    @Column(name = "admin_period_override", nullable = false)
    private val adminPeriodOverride: Boolean = false,

    @Column(name = "admin_start_on")
    private val adminStartOn: LocalDate? = null,

    @Column(name = "admin_end_on")
    private val adminEndOn: LocalDate? = null,
) {
    // 관리자가 고친 값이 있으면 그 값을 쓴다
    val displayTitle: String?
        get() = adminTitle ?: title

    val description: String?
        get() = adminExcerpt ?: excerpt

    val startDate: LocalDate?
        get() = if (adminPeriodOverride) adminStartOn else startOn

    /** 확인된 종료일. 30일 규칙으로 정한 날짜는 사용자에게 보이지 않으므로 여기 담지 않는다 */
    val endDate: LocalDate?
        get() = if (adminPeriodOverride) adminEndOn else endOn

    val firstObservedOn: LocalDate
        get() = firstObservedAt.toLocalDate()

    /** 시작일을 못 찾으면 진행 중으로 본다 */
    fun statusOn(today: LocalDate): CollaborationStatus {
        val lastDay: LocalDate? = lastExposedOn()

        return when {
            startDate?.isAfter(today) == true -> CollaborationStatus.UPCOMING
            lastDay?.isBefore(today) == true -> CollaborationStatus.END
            else -> CollaborationStatus.ONGOING
        }
    }

    /** 앱에 처음 노출된 날을 1일째로 세어 3일째까지 */
    fun isNewOn(today: LocalDate): Boolean = today.isBefore(createdAt.toLocalDate().plusDays(NEW_DAYS))

    /**
     * 진행 중으로 보이는 마지막 날. 종료일을 못 찾으면 처음 수집한 날을 1일째로 세어 30일째까지다.
     * 시작 전에 수집한 콜라보가 시작하자마자 끝나지 않게 시작일이 더 늦으면 시작일부터 센다.
     * 관리자가 종료일 없음으로 정한 콜라보는 상시라 끝나지 않는다(null).
     */
    private fun lastExposedOn(): LocalDate? = when {
        endDate != null -> endDate
        adminPeriodOverride -> null
        else -> maxOf(firstObservedOn, startDate ?: firstObservedOn).plusDays(EXPOSURE_DAYS_WITHOUT_END - 1)
    }

    companion object {
        private const val EXPOSURE_DAYS_WITHOUT_END = 30L
        private const val NEW_DAYS = 3L

        private val KOREA_ZONE: ZoneId = ZoneId.of("Asia/Seoul")

        /** 상태와 NEW 를 판정하는 오늘 */
        fun today(): LocalDate = LocalDate.now(KOREA_ZONE)
    }
}
