package com.neki.domain.notification.infra.fcm

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

/**
 * fileName       : FcmTokenMaskTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : FCM 실패 로그용 토큰 마스킹(maskFcmToken) 검증
 */
class FcmTokenMaskTest :
    FunSpec({

        test("긴 토큰은 앞 8자만 남긴다") {
            val token = "cycRmHtdCkPAp4gWXxq8aK:APA91bHQ4aGbVHPCRfBk80"
            val masked: String = maskFcmToken(token)

            masked shouldBe "cycRmHtd..."
            masked shouldNotContain token.drop(8)
        }

        test("8자 이하 토큰은 아무것도 남기지 않는다") {
            maskFcmToken("12345678") shouldBe "***"
            maskFcmToken("") shouldBe "***"
        }
    })
