package com.neki.domain.collaboration.service

import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.CountedPage
import com.neki.core.exception.BusinessException
import com.neki.domain.collaboration.dto.CollaborationCommand
import com.neki.domain.collaboration.dto.CollaborationListing
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationFeed
import com.neki.domain.collaboration.models.CollaborationImage
import com.neki.domain.collaboration.repository.CollaborationRepository
import org.springframework.stereotype.Component
import java.time.LocalDate

/**
 * fileName       : CollaborationService
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 노출 중인 콜라보 조회와 관리자용 전체 조회·수정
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

    /** 관리자용. 숨긴 콜라보도 포함한다 */
    // ponytail: getFeed 처럼 조건에 맞는 전체를 읽어 상태를 메모리에서 거른다. 상태 규칙을 SQL 로 한 벌 더 두지 않으려는 것으로,
    // 수천 건이 되면 getFeed 와 함께 바꾼다
    fun getAllCollaborations(query: CollaborationQuery.GetAllCollaborations): CollaborationListing {
        val today: LocalDate = Collaboration.today()
        val anyBrand: List<Collaboration> = collaborationRepository.findAll(query.hidden, query.keyword)
            .filter { query.status == null || it.statusOn(today) == query.status }
        val matched: List<Collaboration> = anyBrand.filter { query.brandId == null || it.brandId == query.brandId }

        return CollaborationListing(
            page = CountedPage(
                items = matched.drop(query.pagination.offset).take(query.pagination.size),
                totalCount = matched.size.toLong(),
                size = query.pagination.size,
            ),
            countByBrandId = anyBrand.groupingBy { it.brandId }.eachCount(),
            today = today,
        )
    }

    /** 관리자용. 숨긴 콜라보도 찾는다 */
    fun getAnyCollaboration(query: CollaborationQuery.GetCollaboration): Collaboration =
        collaborationRepository.findById(query.collaborationId) ?: throw BusinessException(ResultCode.NOT_FOUND)

    fun overrideCollaboration(command: CollaborationCommand.OverrideCollaboration): Collaboration {
        val startOn: LocalDate? = command.period?.startOn
        val endOn: LocalDate? = command.period?.endOn
        if (startOn != null && endOn != null && startOn.isAfter(endOn)) {
            throw BusinessException(ResultCode.INVALID_PARAMETER)
        }

        return getAnyCollaboration(CollaborationQuery.GetCollaboration(command.collaborationId)).apply {
            overrideByAdmin(command.hidden, command.title, command.excerpt, command.period)
        }
    }
}
