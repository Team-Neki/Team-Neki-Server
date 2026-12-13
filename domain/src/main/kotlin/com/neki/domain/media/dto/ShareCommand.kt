package com.neki.domain.media.dto

/**
 * fileName       : ShareCommand
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : Share domain command
 */
object ShareCommand {
    data class IssueShareLink(val userId: Long, val storageKey: String)

    /** 공유 토큰으로 받은 사람(userId) 소유 media 를 확보한다 */
    data class CopySharedMedia(val userId: Long, val token: String)
}
