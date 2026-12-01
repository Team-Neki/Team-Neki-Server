package com.neki.domain.user.infra.cache.redis

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.domain.user.infra.cache.AuthCachePort
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKeysPayload
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * fileName       : RedisCacheService
 * author         : darren
 * date           : 2026. 01. 12.
 * description    : Redis 캐시 직접 제어 서비스
 *
 */
@Profile("prod")
@Component
class AuthRedisCacheAdapter(
    private val redisTemplate: RedisTemplate<String, Any>,
    private val objectMapper: ObjectMapper,
) : AuthCachePort {

    private val log = LoggerFactory.getLogger(javaClass)

    // Redis 장애(연결 실패, 명령 timeout)는 로그인을 막지 않는다. 조회 실패는 캐시 미스로 보고
    // 호출부가 공개키를 provider 에서 직접 받는다. 처리된 장애라 ERROR(Discord 알림) 대신 WARN 으로 남긴다.
    override fun setPublicKeys(key: String, value: OIDCPublicKeysPayload, ttl: Duration) {
        try {
            redisTemplate.opsForValue().set(key, value, ttl)
        } catch (e: Exception) {
            log.warn("[AuthCache] Failed to set OIDC public keys for key: $key", e)
        }
    }

    override fun getPublicKeys(key: String): OIDCPublicKeysPayload? {
        val value: Any = try {
            redisTemplate.opsForValue().get(key)
        } catch (e: Exception) {
            log.warn("[AuthCache] Failed to get OIDC public keys for key: $key, falling back to provider", e)
            null
        } ?: return null

        return try {
            objectMapper.convertValue(value, OIDCPublicKeysPayload::class.java)
        } catch (e: Exception) {
            log.error("[AuthCache] Failed to deserialize OIDC public keys for key: $key", e)
            null
        }
    }

    override fun clearPublicKeys(key: String) {
        try {
            redisTemplate.delete(key)
        } catch (e: Exception) {
            log.warn("[AuthCache] Failed to clear OIDC public keys for key: $key", e)
        }
    }
}
