package com.neki.domain.user.infra.security.oauth

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.user.infra.cache.AuthCachePort
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKey
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKeysPayload
import com.neki.domain.user.infra.security.oauth.helper.OauthHelper
import com.neki.domain.user.infra.security.oauth.helper.OidcPublicKeyNotFoundException
import com.neki.domain.user.infra.security.oauth.oidc.Oidc
import com.neki.domain.user.infra.security.oauth.registry.OauthHelperRegistry
import com.neki.domain.user.infra.security.oauth.registry.OidcRegistry
import com.neki.domain.user.models.OauthUserInfo
import com.neki.domain.user.models.Platform
import com.neki.domain.user.models.ProviderType
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify

/**
 * fileName       : OidcTokenValidatorAdapterTest
 * description    : 토큰의 kid 가 공개키 목록에 없을 때만 provider 별 공개키 캐시를 비우고 재검증하는지 검증
 */
class OidcTokenValidatorAdapterTest :
    FunSpec({

        val idToken = "id-token"
        val keys = OIDCPublicKeysPayload(mutableListOf(OIDCPublicKey("kid-1", "RS256", "sig", "n", "AQAB")))

        class Fixture(providerType: ProviderType) {
            val cache: AuthCachePort = mockk()
            val oidc: Oidc = mockk()
            val helper: OauthHelper = mockk()
            val validator: OidcTokenValidatorAdapter

            init {
                every { cache.clearPublicKeys(any()) } just runs
                every { oidc.providerType } returns providerType
                every { oidc.getOIDCPublicKey() } returns keys
                every { helper.providerType } returns providerType
                validator =
                    OidcTokenValidatorAdapter(OidcRegistry(listOf(oidc)), OauthHelperRegistry(listOf(helper)), cache)
            }
        }

        test("Apple 토큰의 kid 가 공개키 목록에 없으면 Apple 공개키 캐시를 비우고 다시 검증한다") {
            // Given
            val f = Fixture(ProviderType.APPLE)
            val userInfo = OauthUserInfo(ProviderType.APPLE, "apple-sub", null, null, null)
            every { f.helper.getOauthInfoByIdToken(idToken, keys, Platform.IOS) } throws
                OidcPublicKeyNotFoundException("kid-new") andThen userInfo

            // When
            val result: OauthUserInfo = f.validator.validateIdToken(idToken, ProviderType.APPLE, Platform.IOS)

            // Then
            result shouldBe userInfo
            verify(exactly = 1) { f.cache.clearPublicKeys(AuthCacheKeys.APPLE_OIDC_KEY) }
            verify(exactly = 0) { f.cache.clearPublicKeys(AuthCacheKeys.KAKAO_OIDC_KEY) }
            verify(exactly = 2) { f.oidc.getOIDCPublicKey() }
        }

        test("Kakao 토큰의 kid 가 공개키 목록에 없으면 Kakao 공개키 캐시를 비우고 다시 검증한다") {
            // Given
            val f = Fixture(ProviderType.KAKAO)
            val userInfo = OauthUserInfo(ProviderType.KAKAO, "kakao-sub", null, null, null)
            every { f.helper.getOauthInfoByIdToken(idToken, keys, Platform.ANDROID) } throws
                OidcPublicKeyNotFoundException("kid-new") andThen userInfo

            // When
            val result: OauthUserInfo = f.validator.validateIdToken(idToken, ProviderType.KAKAO, Platform.ANDROID)

            // Then
            result shouldBe userInfo
            verify(exactly = 1) { f.cache.clearPublicKeys(AuthCacheKeys.KAKAO_OIDC_KEY) }
        }

        test("다시 받은 공개키에도 kid 가 없으면 한 번만 재시도하고 INVALID_TOKEN_ERROR 로 실패한다") {
            // Given
            val f = Fixture(ProviderType.APPLE)
            every { f.helper.getOauthInfoByIdToken(idToken, keys, Platform.IOS) } throws
                OidcPublicKeyNotFoundException("kid-forged")

            // When
            val exception: BusinessException = shouldThrow<BusinessException> {
                f.validator.validateIdToken(idToken, ProviderType.APPLE, Platform.IOS)
            }

            // Then
            exception.resultCode shouldBe ResultCode.INVALID_TOKEN_ERROR
            verify(exactly = 1) { f.cache.clearPublicKeys(AuthCacheKeys.APPLE_OIDC_KEY) }
            verify(exactly = 2) { f.helper.getOauthInfoByIdToken(idToken, keys, Platform.IOS) }
        }

        listOf(ResultCode.EXPIRED_TOKEN_ERROR, ResultCode.INVALID_TOKEN_ERROR).forEach { resultCode ->
            test("kid 미스가 아닌 검증 실패($resultCode)는 캐시를 비우지 않고 재검증 없이 그대로 던진다") {
                // Given
                val f = Fixture(ProviderType.APPLE)
                every { f.helper.getOauthInfoByIdToken(idToken, keys, Platform.IOS) } throws
                    BusinessException(resultCode)

                // When
                val exception: BusinessException = shouldThrow<BusinessException> {
                    f.validator.validateIdToken(idToken, ProviderType.APPLE, Platform.IOS)
                }

                // Then
                exception.resultCode shouldBe resultCode
                verify(exactly = 0) { f.cache.clearPublicKeys(any()) }
                verify(exactly = 1) { f.oidc.getOIDCPublicKey() }
            }
        }
    })
