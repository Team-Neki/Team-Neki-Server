package com.neki.api.media.application.dto

import com.neki.domain.media.models.SharedImageContent
import java.time.Duration
import java.time.LocalDateTime

/**
 * fileName       : ShareResult
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : Share application 결과
 */
object ShareResult {
    data class IssueShareLink(val token: String, val expiresAt: LocalDateTime)

    /**
     * content: 전달 방식별 결과 (Binary / Redirect)
     * maxAge: Cache-Control max-age (min(남은 시간, cacheMaxAge))
     * expiresAt: 링크 만료 일시 (X-Share-Expires-At)
     */
    data class ViewSharedImage(val content: SharedImageContent, val maxAge: Duration, val expiresAt: LocalDateTime)

    /** HEAD 응답용. ViewSharedImage 에서 content 만 뺀 값 */
    data class HeadSharedImage(val maxAge: Duration, val expiresAt: LocalDateTime)

    /** 받은 사람 소유 media id (새로 만들었거나 재사용한 행) */
    data class CopySharedMedia(val mediaId: Long)
}
