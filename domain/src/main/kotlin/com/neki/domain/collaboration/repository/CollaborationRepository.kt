package com.neki.domain.collaboration.repository

import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationImage

/**
 * fileName       : CollaborationRepository
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 조회. Exposed 가 붙은 조회는 관리자가 숨긴 콜라보를 돌려주지 않는다
 */
interface CollaborationRepository {

    fun findAllExposed(): List<Collaboration>

    fun findExposedById(id: Long): Collaboration?

    /** 원문 순서 */
    fun findImages(collaborationId: Long): List<CollaborationImage>

    fun findMainImages(collaborationIds: List<Long>): List<CollaborationImage>

    /** 숨긴 콜라보도 포함해 원문 게시일 최신순. null 인 조건은 걸지 않는다 */
    fun findAll(hidden: Boolean?, keyword: String?): List<Collaboration>

    /** 숨긴 콜라보도 포함한다 */
    fun findById(id: Long): Collaboration?
}
