package com.neki.domain.notification.models

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * fileName       : NotificationEnumContractTest
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 알림 도메인 enum/VO 계약 고정.
 *   - MessageTone 선언 순서(톤 배정이 entries 를 인덱스로 참조, 원본: Team-Neki-Notification
 *     docs/prd/notification-copy-spec.md 5절)
 *   - NotificationType.fallbackTone 매핑(copy-spec 1절), MessageVariable token 문자열(copy-spec 3절)
 *   - SendTarget 생성과 variables 기본값
 *   - NotificationType/MessageTone/PushSendStatus 상수 이름(notification_log VARCHAR 저장값 계약)
 */
class NotificationEnumContractTest :
    FunSpec({

        context("MessageTone 선언 순서") {
            test("MessageTone entries 순서는 정확히 INFORMATIVE, FRIENDLY, SUGGESTIVE 다") {
                withClue("선언 순서가 의미를 가진다: 톤 배정이 MessageTone.entries 를 floorMod 결과로 인덱싱한다") {
                    MessageTone.entries shouldBe
                        listOf(MessageTone.INFORMATIVE, MessageTone.FRIENDLY, MessageTone.SUGGESTIVE)
                }
            }
        }

        context("NotificationType.fallbackTone") {
            test("WEEKLY_REMINDER 의 fallbackTone 은 INFORMATIVE 다") {
                NotificationType.WEEKLY_REMINDER.fallbackTone shouldBe MessageTone.INFORMATIVE
            }

            test("WEEKEND_EXPLORE 의 fallbackTone 은 INFORMATIVE 다") {
                NotificationType.WEEKEND_EXPLORE.fallbackTone shouldBe MessageTone.INFORMATIVE
            }

            test("HOLIDAY_EXPLORE 의 fallbackTone 은 SUGGESTIVE 다") {
                NotificationType.HOLIDAY_EXPLORE.fallbackTone shouldBe MessageTone.SUGGESTIVE
            }
        }

        context("MessageVariable token 문자열") {
            test("MessageVariable token 은 copy-spec 과 일치한다") {
                MessageVariable.RECENT_UPLOAD_DAY.token shouldBe "최근 업로드 요일"
                MessageVariable.HOLIDAY_NAME.token shouldBe "공휴일명"
            }
        }

        context("SendTarget") {
            test("SendTarget 의 variables 기본값은 빈 맵이다") {
                val target = SendTarget(
                    userId = 42L,
                    fcmToken = "token-abc",
                )

                target.userId shouldBe 42L
                target.fcmToken shouldBe "token-abc"
                withClue("variables 는 빈 맵이 기본값이어야 한다") {
                    target.variables.isEmpty() shouldBe true
                }
            }

            test("SendTarget 은 전달받은 variables 를 그대로 보관한다") {
                val vars = mapOf(MessageVariable.RECENT_UPLOAD_DAY to "지난 토요일")
                val target = SendTarget(
                    userId = 7L,
                    fcmToken = "token-xyz",
                    variables = vars,
                )

                target.variables shouldBe vars
                target.variables[MessageVariable.RECENT_UPLOAD_DAY] shouldBe "지난 토요일"
            }
        }

        context("notification_log 저장값 계약: enum 상수 이름") {
            test("NotificationType 상수 이름은 notification_type 저장값과 같다") {
                NotificationType.entries.map { it.name } shouldBe
                    listOf("WEEKLY_REMINDER", "WEEKEND_EXPLORE", "HOLIDAY_EXPLORE")
            }

            test("MessageTone 상수 이름은 message_tone 저장값과 같다") {
                MessageTone.entries.map { it.name } shouldBe listOf("INFORMATIVE", "FRIENDLY", "SUGGESTIVE")
            }

            test("PushSendStatus 상수 이름은 fcm_result 저장값과 같다") {
                PushSendStatus.entries.map { it.name } shouldBe listOf("SUCCESS", "FAILED", "SKIPPED")
            }
        }
    })
