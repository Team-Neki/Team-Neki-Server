package com.neki.domain.user.infra.security.oauth.helper

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.domain.user.infra.security.config.OauthProperties
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKey
import com.neki.domain.user.infra.security.oauth.dto.OIDCPublicKeysPayload
import com.neki.domain.user.models.Platform
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.Base64

/**
 * fileName       : OauthHelperKidMissTest
 * description    : 토큰의 kid 가 공개키 목록에 없을 때 helper 가 재시도 신호인 OidcPublicKeyNotFoundException 을 던지는지 검증
 */
class OauthHelperKidMissTest :
    FunSpec({

        val keys = OIDCPublicKeysPayload(mutableListOf(OIDCPublicKey("kid-1", "RS256", "sig", "n", "AQAB")))

        // kid 조회는 서명 검증 전에 일어나므로 헤더만 유효하면 된다
        fun tokenWithKid(kid: String): String {
            val header: String = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("""{"alg":"RS256","kid":"$kid"}""".toByteArray())
            return "$header.payload.signature"
        }

        val helpers: List<OauthHelper> = listOf(
            AppleOauthHelper(OauthProperties(), ObjectMapper()),
            KakaoOauthHelper(OauthProperties(), ObjectMapper()),
        )

        helpers.forEach { helper ->
            test("${helper.providerType} helper 는 kid 가 공개키 목록에 없으면 OidcPublicKeyNotFoundException 을 던진다") {
                val exception: OidcPublicKeyNotFoundException = shouldThrow<OidcPublicKeyNotFoundException> {
                    helper.getOauthInfoByIdToken(tokenWithKid("kid-rotated"), keys, Platform.IOS)
                }

                exception.kid shouldBe "kid-rotated"
            }
        }
    })
