package com.neki.admin.collaboration.application

import com.neki.admin.collaboration.api.dto.CollaborationAdminDto
import com.neki.domain.collaboration.dto.CollaborationCommand
import com.neki.domain.collaboration.dto.CollaborationListing
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.service.CollaborationService
import com.neki.domain.map.repository.BrandRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class AdminCollaborationFacade(
    private val collaborationService: CollaborationService,
    private val brandRepository: BrandRepository,
) {
    private val log: Logger = LoggerFactory.getLogger(javaClass)

    fun getCollaborations(
        query: CollaborationQuery.GetAllCollaborations,
    ): CollaborationAdminDto.Response.GetCollaborations {
        val listing: CollaborationListing = collaborationService.getAllCollaborations(query)
        val mainImageKeys: Map<Long, String> = collaborationService.getMainImages(listing.page.items)
            .associate { it.id.collaborationId to it.storageKey }

        return CollaborationAdminDto.Response.GetCollaborations.of(
            listing,
            brandNames(),
            mainImageKeys,
            Collaboration.today(),
        )
    }

    fun getCollaboration(collaborationId: Long): CollaborationAdminDto.Response.GetCollaboration =
        toResponse(collaborationService.getAnyCollaboration(CollaborationQuery.GetCollaboration(collaborationId)))

    // 전체 저장이라 빠뜨린 값은 지워진다. 고친 사람과 이전 값을 남기는 컬럼이 없어 되돌릴 수 있게 바꾸기 전 값을 로그로 남긴다
    @Transactional
    fun overrideCollaboration(
        command: CollaborationCommand.OverrideCollaboration,
        adminId: Long,
    ): CollaborationAdminDto.Response.GetCollaboration {
        val before: CollaborationAdminDto.Response.GetCollaboration = getCollaboration(command.collaborationId)
        val collaboration: Collaboration = collaborationService.overrideCollaboration(command)
        log.info(
            "[AdminCollaborationOverride] collaborationId={} adminId={} before={}",
            collaboration.id,
            adminId,
            before.admin,
        )
        return toResponse(collaboration)
    }

    private fun toResponse(collaboration: Collaboration): CollaborationAdminDto.Response.GetCollaboration =
        CollaborationAdminDto.Response.GetCollaboration.of(
            collaboration,
            brandNames()[collaboration.brandId],
            collaborationService.getImages(collaboration).map { it.storageKey },
            Collaboration.today(),
        )

    private fun brandNames(): Map<Long, String> = brandRepository.findAll().associate { it.id!! to it.name }
}
