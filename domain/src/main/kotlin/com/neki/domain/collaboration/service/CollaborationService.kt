package com.neki.domain.collaboration.service

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationFeed
import com.neki.domain.collaboration.models.CollaborationImage
import com.neki.domain.collaboration.repository.CollaborationRepository
import org.springframework.stereotype.Component

/**
 * fileName       : CollaborationService
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 노출 중인 콜라보 조회
 */
@Component
class CollaborationService(private val collaborationRepository: CollaborationRepository) {

    // ponytail: 요청마다 전체(2026-12 staging 645건)를 읽어 메모리에서 거르고 정렬한다. 상태가 오늘 날짜로 정해지고
    // 정렬에 다른 도메인의 브랜드 이름이 들어가서다. 수천 건이 되면 짧은 TTL 캐시나 SQL 정렬로 바꾼다
    fun getFeed(brands: List<CollaborationBrand>): CollaborationFeed =
        CollaborationFeed(collaborationRepository.findAllExposed(), brands, Collaboration.today())

    fun getCollaboration(query: CollaborationQuery.GetCollaboration): Collaboration =
        collaborationRepository.findExposedById(query.collaborationId)
            ?: throw BusinessException(ResultCode.NOT_FOUND)

    fun getImages(collaboration: Collaboration): List<CollaborationImage> =
        collaborationRepository.findImages(collaboration.id)

    fun getMainImages(collaborations: List<Collaboration>): List<CollaborationImage> = if (collaborations.isEmpty()) {
        emptyList()
    } else {
        collaborationRepository.findMainImages(collaborations.map { it.id })
    }
}
