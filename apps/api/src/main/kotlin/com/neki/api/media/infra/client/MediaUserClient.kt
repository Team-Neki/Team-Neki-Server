package com.neki.api.media.infra.client

import com.neki.api.user.application.CheckActiveUserUseCase
import com.neki.api.user.application.dto.UserResult
import com.neki.domain.media.client.UserClient
import com.neki.domain.user.dto.UserQuery
import org.springframework.stereotype.Component

/**
 * fileName       : MediaUserClient
 * author         : darren
 * date           : 2026. 11. 29.
 * description    : monolithic architecture user client
 */
@Component
class MediaUserClient(private val checkActiveUserUseCase: CheckActiveUserUseCase) : UserClient {

    override fun isActiveUser(userId: Long): Boolean {
        val result: UserResult.CheckActiveUser = checkActiveUserUseCase.execute(UserQuery.GetUser(userId = userId))

        return result.active
    }
}
