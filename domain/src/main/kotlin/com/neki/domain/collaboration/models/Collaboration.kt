package com.neki.domain.collaboration.models

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * fileName       : Collaboration
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Workflow 가 수집해 쓰는 tb_collaboration. 노출 규칙은 기획 "8-2 · 콜라보 프레임" 을 따른다
 *
 * 서버는 admin_* 만 쓴다. 나머지 컬럼은 updatable = false 로 막아, 관리자가 저장하는 사이 Workflow 가 다시 반영한 값을 옛 값으로
 * 덮지 않게 한다.
 */
@Entity
@Table(name = "tb_collaboration")
class Collaboration(
    @Id
    val id: Long,

    @Column(name = "brand_id", nullable = false, updatable = false)
    val brandId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20, updatable = false)
    val sourceType: CollaborationSourceType,

    @Column(name = "source_url", nullable = false, length = 500, updatable = false)
    val sourceUrl: String,

    @Column(name = "title", length = 255, updatable = false)
    val title: String?,

    @Column(name = "excerpt", columnDefinition = "TEXT", updatable = false)
    val excerpt: String?,

    @Column(name = "start_on", updatable = false)
    val startOn: LocalDate?,

    @Column(name = "end_on", updatable = false)
    val endOn: LocalDate?,

    /** 원문 게시일. 확인하지 못하면 null */
    @Column(name = "published_on", updatable = false)
    val publishedOn: LocalDate?,

    /** 처음 수집한 시각 (KST) */
    @Column(name = "first_observed_at", nullable = false, updatable = false)
    val firstObservedAt: LocalDateTime,

    /** 처음 앱에 반영한 시각 (KST) */
    @Column(name = "created_at", nullable = false, updatable = false)
    private val createdAt: LocalDateTime,

    @Column(name = "admin_hidden", nullable = false)
    var adminHidden: Boolean = false,

    @Column(name = "admin_title", length = 255)
    var adminTitle: String? = null,

    @Column(name = "admin_excerpt", columnDefinition = "TEXT")
    var adminExcerpt: String? = null,

    @Column(name = "admin_period_override", nullable = false)
    var adminPeriodOverride: Boolean = false,

    @Column(name = "admin_start_on")
    var adminStartOn: LocalDate? = null,

    @Column(name = "admin_end_on")
    var adminEndOn: LocalDate? = null,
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

    /** 관리자 값을 통째로 바꾼다. null 인 값은 수집한 값으로 돌아간다 */
    fun overrideByAdmin(hidden: Boolean, title: String?, excerpt: String?, period: AdminPeriod?) {
        adminHidden = hidden
        adminTitle = title
        adminExcerpt = excerpt
        adminPeriodOverride = period != null
        adminStartOn = period?.startOn
        adminEndOn = period?.endOn
    }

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

    /** 관리자가 정한 기간. endOn 이 null 이면 끝나지 않는 상시 콜라보다 */
    data class AdminPeriod(val startOn: LocalDate?, val endOn: LocalDate?)

    companion object {
        private const val EXPOSURE_DAYS_WITHOUT_END = 30L
        private const val NEW_DAYS = 3L

        private val KOREA_ZONE: ZoneId = ZoneId.of("Asia/Seoul")

        /** 상태와 NEW 를 판정하는 오늘 */
        fun today(): LocalDate = LocalDate.now(KOREA_ZONE)
    }
}
