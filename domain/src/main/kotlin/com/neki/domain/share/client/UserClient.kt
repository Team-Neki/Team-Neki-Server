package com.neki.domain.share.client

/**
 * fileName       : UserClient
 * author         : darren
 * date           : 2026. 11. 29.
 * description    : share 도메인이 user 도메인을 호출하는 인터페이스
 */
interface UserClient {

    /** 탈퇴했거나 없는 사용자면 false */
    fun isActiveUser(userId: Long): Boolean
}
