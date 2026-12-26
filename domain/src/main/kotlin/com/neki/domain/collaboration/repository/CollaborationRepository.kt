package com.neki.domain.collaboration.repository

import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationImage

/**
 * fileName       : CollaborationRepository
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 조회. 관리자가 숨긴 콜라보는 돌려주지 않는다
 */
interface CollaborationRepository {

    fun findAllExposed(): List<Collaboration>

    fun findExposedById(id: Long): Collaboration?

    /** 원문 순서 */
    fun findImages(collaborationId: Long): List<CollaborationImage>

    fun findMainImages(collaborationIds: List<Long>): List<CollaborationImage>
}
