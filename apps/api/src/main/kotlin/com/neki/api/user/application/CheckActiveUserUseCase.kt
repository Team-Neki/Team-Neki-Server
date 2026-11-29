package com.neki.api.user.application

import com.neki.api.user.application.dto.UserResult
import com.neki.core.annotation.UseCase
import com.neki.domain.user.dto.UserQuery
import com.neki.domain.user.service.UserService

/**
 * fileName       : CheckActiveUserUseCase
 * author         : darren
 * date           : 2026. 11. 29.
 * description    : 사용자가 활성(탈퇴하지 않음) 상태인지 조회. 다른 도메인이 소유자 상태를 확인할 때 쓴다
 */
@UseCase
class CheckActiveUserUseCase(private val userService: UserService) {

    fun execute(query: UserQuery.GetUser): UserResult.CheckActiveUser =
        UserResult.CheckActiveUser(userId = query.userId, active = userService.isActiveUser(query))
}
