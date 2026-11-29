package com.neki.domain.user.infra.security.oauth

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.user.infra.cache.AuthCachePort
import com.neki.domain.user.infra.security.config.Apple
import com.neki.domain.user.infra.security.config.OauthProperties
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKey
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKeysPayload
import com.neki.domain.user.infra.security.oauth.helper.OauthHelper
import com.neki.domain.user.infra.security.oauth.oidc.AppleOidc
import com.neki.domain.user.infra.security.oauth.oidc.Oidc
import com.neki.domain.user.infra.security.oauth.registry.OauthHelperRegistry
import com.neki.domain.user.infra.security.oauth.registry.OidcRegistry
import com.neki.domain.user.models.OauthUserInfo
import com.neki.domain.user.models.Platform
import com.neki.domain.user.models.ProviderType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import java.time.Duration

/**
 * fileName       : AppleOidcCacheTest
 * description    : Apple OIDC 공개키 캐시와 검증 실패 시 Apple 캐시 무효화 검증
 */
class AppleOidcCacheTest :
    FunSpec({

        val jwksUri = "https://appleid.apple.com/auth/keys"
        val keys = OIDCPublicKeysPayload(mutableListOf(OIDCPublicKey("kid-1", "RS256", "sig", "n", "AQAB")))

        fun appleOidc(cache: AuthCachePort): Pair<AppleOidc, MockRestServiceServer> {
            val builder: RestClient.Builder = RestClient.builder()
            val server: MockRestServiceServer = MockRestServiceServer.bindTo(builder).build()
            val properties = OauthProperties(apple = Apple(jwksUri = jwksUri))
            return AppleOidc(builder.build(), properties, cache) to server
        }

        test("캐시에 공개키가 있으면 Apple JWKS 를 호출하지 않는다") {
            // Given
            val cache = mockk<AuthCachePort>()
            every { cache.getPublicKeys(AuthCacheKeys.APPLE_OIDC_KEY) } returns keys
            val (oidc, server) = appleOidc(cache)

            // When
            val result: OIDCPublicKeysPayload = oidc.getOIDCPublicKey()

            // Then
            result shouldBe keys
            server.verify()
        }

        test("캐시가 비어 있으면 Apple JWKS 를 호출하고 14일 TTL 로 캐시한다") {
            // Given
            val cache = mockk<AuthCachePort>()
            every { cache.getPublicKeys(AuthCacheKeys.APPLE_OIDC_KEY) } returns null
            every { cache.setPublicKeys(any(), any(), any()) } just runs
            val (oidc, server) = appleOidc(cache)
            server.expect(requestTo(jwksUri)).andRespond(
                withSuccess(
                    """{"keys":[{"kid":"kid-1","alg":"RS256","use":"sig","n":"n","e":"AQAB"}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

            // When
            val result: OIDCPublicKeysPayload = oidc.getOIDCPublicKey()

            // Then
            result shouldBe keys
            server.verify()
            verify(exactly = 1) { cache.setPublicKeys(AuthCacheKeys.APPLE_OIDC_KEY, keys, Duration.ofDays(14)) }
        }

        test("Apple 토큰 검증이 실패하면 Apple 공개키 캐시를 비우고 다시 검증한다") {
            // Given
            val cache = mockk<AuthCachePort>()
            every { cache.clearPublicKeys(any()) } just runs
            val oidc = mockk<Oidc>()
            every { oidc.providerType } returns ProviderType.APPLE
            every { oidc.getOIDCPublicKey() } returns keys
            val helper = mockk<OauthHelper>()
            every { helper.providerType } returns ProviderType.APPLE
            val userInfo = OauthUserInfo(ProviderType.APPLE, "apple-sub", null, null, null)
            every { helper.getOauthInfoByIdToken("id-token", keys, Platform.IOS) } throws
                BusinessException(ResultCode.INVALID_TOKEN_ERROR) andThen userInfo
            val validator =
                OidcTokenValidatorAdapter(OidcRegistry(listOf(oidc)), OauthHelperRegistry(listOf(helper)), cache)

            // When
            val result: OauthUserInfo = validator.validateIdToken("id-token", ProviderType.APPLE, Platform.IOS)

            // Then
            result shouldBe userInfo
            verify(exactly = 1) { cache.clearPublicKeys(AuthCacheKeys.APPLE_OIDC_KEY) }
            verify(exactly = 0) { cache.clearPublicKeys(AuthCacheKeys.KAKAO_OIDC_KEY) }
        }
    })
