package com.neki.domain.collaboration.models

import com.neki.core.domain.vo.Page
import com.neki.core.domain.vo.Pagination
import java.time.LocalDate

/**
 * fileName       : CollaborationFeed
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 노출 중인 콜라보 전체. 목록·필터·배너가 같은 규칙으로 거르고 정렬하게 한곳에 둔다
 */
class CollaborationFeed(
    collaborations: List<Collaboration>,
    /** 브랜드 칩([brandCounts])은 이 순서를 그대로 쓴다 */
    private val brands: List<CollaborationBrand>,
    val today: LocalDate,
) {
    private val brandById: Map<Long, CollaborationBrand> = brands.associateBy { it.id }

    // 지도에 없는 브랜드는 상세의 "가까운 매장 찾기" 로 갈 곳이 없어 뺀다
    private val collaborations: List<Collaboration> = collaborations.filter { it.brandId in brandById }

    fun brandOf(collaboration: Collaboration): CollaborationBrand = brandById.getValue(collaboration.brandId)

    /**
     * 처음 수집된 날 최신순 -> 오픈일 빠른 순 -> 브랜드 이름 가나다순 -> ID 순. 상태로 묶지 않는다.
     */
    fun page(filter: CollaborationFilter, pagination: Pagination): Page<Collaboration> {
        val sorted: List<Collaboration> = filtered(filter).sortedWith(
            compareByDescending<Collaboration> { it.firstObservedOn }
                .thenBy(nullsLast()) { it.startDate }
                .thenBy { brandOf(it).name }
                .thenBy { it.id },
        )

        return pagination.slice(sorted.drop(pagination.offset).take(pagination.limit))
    }

    /**
     * 최근 7일 안에 시작한 진행 중 콜라보 전부. 3개가 안 되면 진행 중을 시작일 최신순으로 채워 3개.
     * 시작일을 못 찾으면 처음 수집한 날로 본다.
     */
    fun banners(): List<Collaboration> {
        val ongoing: List<Collaboration> = collaborations
            .filter { it.statusOn(today) == CollaborationStatus.ONGOING }
            .sortedWith(
                compareByDescending<Collaboration> { openedOn(it) }
                    .thenByDescending(nullsFirst()) { it.publishedOn }
                    .thenBy(nullsLast()) { it.endDate }
                    .thenBy { brandOf(it).name }
                    .thenBy { it.id },
            )
        val recentCount: Int = ongoing.count { openedOn(it).isAfter(today.minusDays(BANNER_RECENT_DAYS)) }

        return ongoing.take(maxOf(recentCount, BANNER_MIN_COUNT))
    }

    /**
     * 브랜드 칩. 고른 브랜드는 무시하고 나머지 필터에 맞는 콜라보가 1개 이상 있는 브랜드만 담아서,
     * 칩을 골라도 칩 목록이 바뀌지 않는다. 건수는 filter 를 전부 적용한 현재 목록 기준이라 0 일 수 있다.
     */
    fun brandCounts(filter: CollaborationFilter): Map<CollaborationBrand, Int> {
        val selectableIds: Set<Long> = filtered(filter.copy(brandIds = emptySet())).map { it.brandId }.toSet()
        val counts: Map<Long, Int> = filtered(filter).groupingBy { it.brandId }.eachCount()

        return brands.filter { it.id in selectableIds }.associateWith { counts[it.id] ?: 0 }
    }

    fun statusCounts(filter: CollaborationFilter): Map<CollaborationStatus, Int> {
        val counts: Map<CollaborationStatus, Int> = filtered(filter).groupingBy { it.statusOn(today) }.eachCount()

        return CollaborationStatus.entries.associateWith { counts[it] ?: 0 }
    }

    /** 필터끼리는 AND, 한 필터 안의 값끼리는 OR. 비어 있으면 그 필터를 걸지 않는다 */
    private fun filtered(filter: CollaborationFilter): List<Collaboration> = collaborations
        .filter { it.id !in filter.excludeIds }
        .filter { filter.brandIds.isEmpty() || it.brandId in filter.brandIds }
        .filter { filter.statuses.isEmpty() || it.statusOn(today) in filter.statuses }

    private fun openedOn(collaboration: Collaboration): LocalDate =
        collaboration.startDate ?: collaboration.firstObservedOn

    companion object {
        private const val BANNER_RECENT_DAYS = 7L
        private const val BANNER_MIN_COUNT = 3
    }
}
