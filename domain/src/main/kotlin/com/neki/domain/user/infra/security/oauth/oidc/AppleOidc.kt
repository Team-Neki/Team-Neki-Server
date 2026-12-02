package com.neki.domain.user.infra.security.oauth.oidc

import com.neki.domain.user.infra.cache.AuthCachePort
import com.neki.domain.user.infra.security.config.OauthProperties
import com.neki.domain.user.infra.security.oauth.AuthCacheKeys
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKeysPayload
import com.neki.domain.user.models.ProviderType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import java.time.Duration

/**
 * fileName       : AppleOidc
 * author         : darren
 * date           : 2026. 01. 12.
 * description    : Apple OAuth 외부 연동 Adapter
 *
 * 공개키는 KakaoOidc 와 같이 Redis 에 캐시한다. 매 로그인마다 Apple JWKS 를 호출하면
 * 로그인 응답이 0.8~1초 걸린다. 키 회전은 검증 실패 시 OidcTokenValidatorAdapter 가 캐시를 비우고 재조회해 대응한다.
 */
@Component
class AppleOidc(
    private val restClient: RestClient,
    private val oauthProperties: OauthProperties,
    private val authRedisCacheAdapter: AuthCachePort,
) : Oidc {
    override val providerType: ProviderType = ProviderType.APPLE

    override fun getOIDCPublicKey(): OIDCPublicKeysPayload {
        val cached: OIDCPublicKeysPayload? = authRedisCacheAdapter.getPublicKeys(AuthCacheKeys.APPLE_OIDC_KEY)
        if (cached != null) {
            return cached
        }

        val publicKeys: OIDCPublicKeysPayload = restClient.get()
            .uri(oauthProperties.apple.jwksUri)
            .retrieve()
            .body(OIDCPublicKeysPayload::class.java)!!

        authRedisCacheAdapter.setPublicKeys(AuthCacheKeys.APPLE_OIDC_KEY, publicKeys, CACHE_TTL)

        return publicKeys
    }

    companion object {
        // 새 키는 kid 불일치 -> 캐시 무효화로 바로 반영된다. TTL 은 Apple 이 내린 키를 계속 믿는 기간의 상한이다
        private val CACHE_TTL: Duration = Duration.ofDays(1)
    }
}
