package com.neki.domain.collaboration.repository

import com.neki.core.domain.vo.Pagination
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationCondition
import com.neki.domain.collaboration.models.CollaborationCount

/**
 * fileName       : CollaborationRepository
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 읽기 전용 저장소. 숨김(admin_hidden)과 이미지 없는 콜라보는 어디서도 조회하지 않는다
 */
interface CollaborationRepository {

    /**
     * 진행 중 → 진행 예정 → 종료, 같은 상태면 시작일 최신 순, 그다음 id 역순. hasNext 판단용으로 pagination.limit 만큼 읽는다
     */
    fun findAll(condition: CollaborationCondition, pagination: Pagination): List<Collaboration>

    fun countByBrandAndStatus(condition: CollaborationCondition): List<CollaborationCount>

    fun findById(id: Long, condition: CollaborationCondition): Collaboration?
}
