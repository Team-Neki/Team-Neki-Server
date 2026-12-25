package com.neki.domain.media.dto

/**
 * fileName       : ShareQuery
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : Share domain query
 */
object ShareQuery {
    data class ViewSharedImage(val token: String)

    /** HEAD: 링크·사진 검증과 헤더만. 이미지는 읽지 않는다 */
    data class HeadSharedImage(val token: String)
}
