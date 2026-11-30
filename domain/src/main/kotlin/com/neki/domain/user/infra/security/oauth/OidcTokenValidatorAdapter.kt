package com.neki.domain.user.infra.security.oauth

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.user.external.OidcTokenValidator
import com.neki.domain.user.infra.cache.AuthCachePort
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKeysPayload
import com.neki.domain.user.infra.security.oauth.helper.OauthHelper
import com.neki.domain.user.infra.security.oauth.helper.OidcPublicKeyNotFoundException
import com.neki.domain.user.infra.security.oauth.oidc.Oidc
import com.neki.domain.user.infra.security.oauth.registry.OauthHelperRegistry
import com.neki.domain.user.infra.security.oauth.registry.OidcRegistry
import com.neki.domain.user.models.OauthUserInfo
import com.neki.domain.user.models.Platform
import com.neki.domain.user.models.ProviderType
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * fileName       : OidcTokenValidator
 * author         : darren
 * date           : 2026. 1. 14. 17:41
 * description    :
 */
@Component
class OidcTokenValidatorAdapter(
    private val oidcRegistry: OidcRegistry,
    private val oauthHelperRegistry: OauthHelperRegistry,
    private val authRedisCacheAdapter: AuthCachePort,
) : OidcTokenValidator {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    /**
     * 캐시된 공개키로 토큰 검증 시도 및 실패 시 재시도 로직
     * - 1차 시도: 캐시된 공개키로 토큰 검증
     * - 토큰의 kid 가 공개키 목록에 없을 때만: 캐시 무효화 후 1회 재시도 (공개키 로테이션 대응)
     * - 만료, iss/aud 불일치, 서명 오류 등 나머지 실패는 공개키를 다시 받아도 결과가 같으므로 재시도하지 않는다.
     *   재시도하면 잘못된 토큰마다 캐시가 비워지고 provider JWKS 를 호출하게 된다
     */
    override fun validateIdToken(idToken: String, providerType: ProviderType, platform: Platform): OauthUserInfo {
        val oidcAdapter: Oidc = oidcRegistry.getAdapter(providerType)
        val oauthHelperAdapter: OauthHelper = oauthHelperRegistry.getAdapter(providerType)

        return try {
            // 1차 시도: 캐시된 공개키로 토큰 검증
            validateTokenWithPublicKeys(idToken, oidcAdapter, oauthHelperAdapter, platform)
        } catch (e: OidcPublicKeyNotFoundException) {
            // 공개키 캐시가 없는 provider 는 재시도할 이유가 없다 (OidcRegistry 에 어댑터가 없어 여기까지 오지 않는다)
            val cacheKey: String = cacheKeyOf(providerType) ?: throw BusinessException(ResultCode.INVALID_TOKEN_ERROR)
            log.info("[OIDC] kid {} not in cached {} public keys, refreshing", e.kid, providerType)
            authRedisCacheAdapter.clearPublicKeys(cacheKey)
            try {
                validateTokenWithPublicKeys(idToken, oidcAdapter, oauthHelperAdapter, platform)
            } catch (retry: OidcPublicKeyNotFoundException) {
                // 새로 받은 공개키에도 kid 가 없다 = provider 가 발급하지 않은 토큰
                throw BusinessException(ResultCode.INVALID_TOKEN_ERROR)
            }
        }
    }

    private fun cacheKeyOf(providerType: ProviderType): String? = when (providerType) {
        ProviderType.KAKAO -> AuthCacheKeys.KAKAO_OIDC_KEY
        ProviderType.APPLE -> AuthCacheKeys.APPLE_OIDC_KEY
        else -> null
    }

    /**
     * OIDC 공개키를 조회하여 ID Token을 검증합니다.
     * - 공개키는 Redis에 캐싱되어 있을 수 있음
     * - 검증 실패 시 BusinessException 발생
     */
    private fun validateTokenWithPublicKeys(
        idToken: String,
        oidc: Oidc,
        oauthHelper: OauthHelper,
        platform: Platform,
    ): OauthUserInfo {
        val publicKeys: OIDCPublicKeysPayload = oidc.getOIDCPublicKey()
        return oauthHelper.getOauthInfoByIdToken(
            idToken = idToken,
            publicKeys = publicKeys,
            platform = platform,
        )
    }
}
