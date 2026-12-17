package com.neki.domain.media.client

/**
 * fileName       : UserClient
 * author         : darren
 * date           : 2026. 11. 29.
 * description    : media 도메인(공유 링크)이 user 도메인을 호출하는 인터페이스
 */
interface UserClient {

    /** 탈퇴했거나 없는 사용자면 false */
    fun isActiveUser(userId: Long): Boolean
}
