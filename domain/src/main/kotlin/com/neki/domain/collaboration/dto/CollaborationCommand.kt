package com.neki.domain.collaboration.dto

import com.neki.domain.collaboration.models.Collaboration

object CollaborationCommand {
    /** 관리자 값 전체를 이 내용으로 바꾼다. null 인 값은 수집한 값으로 돌아간다 */
    data class OverrideCollaboration(
        val collaborationId: Long,
        val hidden: Boolean,
        val title: String?,
        val excerpt: String?,
        val period: Collaboration.AdminPeriod?,
    )
}
