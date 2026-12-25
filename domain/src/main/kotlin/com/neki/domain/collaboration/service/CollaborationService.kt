package com.neki.domain.collaboration.service

import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.Page
import com.neki.core.exception.BusinessException
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationCondition
import com.neki.domain.collaboration.models.CollaborationCount
import com.neki.domain.collaboration.repository.CollaborationRepository
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.ZoneId

/**
 * fileName       : CollaborationService
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 조회. 노출 브랜드의 콜라보만 내려주고 상태는 오늘(KST) 기준으로 정한다.
 *   visibleBrandIds 는 query 에 없는 값이라 유스케이스가 map 도메인에서 받아 함께 넘긴다
 */
@Component
class CollaborationService(private val collaborationRepository: CollaborationRepository) {

    fun getCollaborations(
        query: CollaborationQuery.GetCollaborations,
        visibleBrandIds: Collection<Long>,
    ): Page<Collaboration> {
        val condition: CollaborationCondition = toCondition(query.filter, visibleBrandIds)
            ?: return Page(emptyList(), false)

        return query.pagination.slice(collaborationRepository.findAll(condition, query.pagination))
    }

    fun countCollaborations(
        query: CollaborationQuery.GetFilter,
        visibleBrandIds: Collection<Long>,
    ): List<CollaborationCount> {
        val condition: CollaborationCondition = toCondition(query.filter, visibleBrandIds) ?: return emptyList()

        return collaborationRepository.countByBrandAndStatus(condition)
    }

    /**
     * 숨김, 이미지 없음, 노출하지 않는 브랜드의 콜라보는 없는 것으로 본다
     */
    fun getCollaboration(query: CollaborationQuery.GetCollaboration, visibleBrandIds: Collection<Long>): Collaboration {
        val condition: CollaborationCondition = toCondition(CollaborationQuery.Filter(), visibleBrandIds)
            ?: throw BusinessException(ResultCode.NOT_FOUND)

        return collaborationRepository.findById(query.collaborationId, condition)
            ?: throw BusinessException(ResultCode.NOT_FOUND)
    }

    /**
     * 브랜드 필터를 노출 브랜드로 좁힌다. 남는 브랜드가 없으면 조회할 것이 없어 null
     */
    private fun toCondition(
        filter: CollaborationQuery.Filter,
        visibleBrandIds: Collection<Long>,
    ): CollaborationCondition? {
        val brandIds: List<Long> = filter.brandIds.ifEmpty { visibleBrandIds.toList() }.filter { it in visibleBrandIds }
        if (brandIds.isEmpty()) return null

        return CollaborationCondition(
            brandIds = brandIds.distinct(),
            statuses = filter.statuses.distinct(),
            excludeIds = filter.excludeIds.distinct(),
            today = LocalDate.now(KOREA_ZONE),
        )
    }

    companion object {
        private val KOREA_ZONE: ZoneId = ZoneId.of("Asia/Seoul")
    }
}
