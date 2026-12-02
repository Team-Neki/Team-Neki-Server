package com.neki.domain.user.infra.cache

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.domain.user.infra.cache.redis.AuthRedisCacheAdapter
import com.neki.domain.user.infra.security.oauth.AuthCacheKeys
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKey
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKeysPayload
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.springframework.dao.QueryTimeoutException
import org.springframework.data.redis.RedisConnectionFailureException
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.ValueOperations
import java.time.Duration

/**
 * fileName       : AuthRedisCacheAdapterTest
 * description    : Redis 장애 시 OIDC 공개키 캐시가 예외 대신 캐시 미스로 동작하는지 검증
 */
class AuthRedisCacheAdapterTest :
    FunSpec({

        val key = AuthCacheKeys.APPLE_OIDC_KEY
        val keys = OIDCPublicKeysPayload(mutableListOf(OIDCPublicKey("kid-1", "RS256", "sig", "n", "AQAB")))

        fun adapterWithFailingRedis(): AuthRedisCacheAdapter {
            val redisTemplate = mockk<RedisTemplate<String, Any>>()
            val valueOps = mockk<ValueOperations<String, Any>>()
            every { redisTemplate.opsForValue() } returns valueOps
            every { valueOps.get(key) } throws QueryTimeoutException("Redis command timed out")
            every { valueOps.set(key, any(), any<Duration>()) } throws RedisConnectionFailureException("down")
            every { redisTemplate.delete(key) } throws RedisConnectionFailureException("down")
            return AuthRedisCacheAdapter(redisTemplate, ObjectMapper())
        }

        test("Redis 조회가 실패하면 예외 대신 null 을 돌려 provider 조회로 넘어가게 한다") {
            adapterWithFailingRedis().getPublicKeys(key) shouldBe null
        }

        test("Redis 저장과 삭제가 실패해도 예외를 던지지 않는다") {
            val adapter: AuthRedisCacheAdapter = adapterWithFailingRedis()

            adapter.setPublicKeys(key, keys, Duration.ofDays(1))
            adapter.clearPublicKeys(key)
        }
    })
