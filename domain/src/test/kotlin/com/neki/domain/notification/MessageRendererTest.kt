package com.neki.domain.notification

import com.neki.domain.notification.models.MessageTone
import com.neki.domain.notification.models.MessageVariable
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.RenderedMessage
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * fileName       : MessageRendererTest
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : MessageRenderer 템플릿 9종과 변수 치환/폴백 규칙 검증
 *   (원본: Team-Neki-Notification docs/prd/notification-copy-spec.md 4절 템플릿, 6절 치환/폴백).
 *   문자열 리터럴은 copy-spec 4절을 그대로 옮긴 것이다. 한국어 띄어쓰기와 HOLIDAY_EXPLORE / FRIENDLY
 *   본문 끝의 "!" 에 주의.
 */
class MessageRendererTest :
    FunSpec({

        fun assertWeeklyReminderFallback(variables: Map<MessageVariable, String?>) {
            val result: RenderedMessage = MessageRenderer.render(
                NotificationType.WEEKLY_REMINDER,
                MessageTone.SUGGESTIVE,
                variables,
            )
            // 변수 없는 INFORMATIVE 템플릿으로 폴백한다.
            result.title shouldBe "일주일 전 사진이 있어요"
            result.body shouldBe "네키에 저장한 네컷을 다시 확인해보세요."
            result.actualTone shouldBe MessageTone.INFORMATIVE
            result.variableApplied shouldBe false
        }

        fun assertHolidayInformativeFallback(variables: Map<MessageVariable, String?>) {
            val result: RenderedMessage = MessageRenderer.render(
                NotificationType.HOLIDAY_EXPLORE,
                MessageTone.INFORMATIVE,
                variables,
            )
            // 변수 없는 SUGGESTIVE 템플릿으로 폴백한다.
            result.title shouldBe "쉬는 날 가기 좋은 포토부스"
            result.body shouldBe "네키 지도에서 가까운 포토부스를 확인해보세요."
            result.actualTone shouldBe MessageTone.SUGGESTIVE
            result.variableApplied shouldBe false
        }

        // 변수가 필요 없는 (type, tone) 조합은 정확한 title/body 로 렌더링되고
        // variableApplied=false, actualTone=assignedTone 이다. 변수가 필요한 템플릿은 아래 context 에서 다룬다.
        context("변수 없는 템플릿") {
            test("WEEKLY_REMINDER INFORMATIVE") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.WEEKLY_REMINDER,
                    MessageTone.INFORMATIVE,
                    emptyMap(),
                )
                result.title shouldBe "일주일 전 사진이 있어요"
                result.body shouldBe "네키에 저장한 네컷을 다시 확인해보세요."
                result.actualTone shouldBe MessageTone.INFORMATIVE
                result.variableApplied shouldBe false
            }

            test("WEEKLY_REMINDER FRIENDLY") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.WEEKLY_REMINDER,
                    MessageTone.FRIENDLY,
                    emptyMap(),
                )
                result.title shouldBe "벌써 일주일 전 네컷이에요"
                result.body shouldBe "지난 사진을 네키에서 다시 꺼내보세요."
                result.actualTone shouldBe MessageTone.FRIENDLY
                result.variableApplied shouldBe false
            }

            // WEEKLY_REMINDER / SUGGESTIVE 는 변수가 필요하다 -> 변수 치환/폴백 context 에서 다룬다.

            // WEEKEND_EXPLORE 는 변수가 전혀 없다(copy-spec 3절).
            test("WEEKEND_EXPLORE INFORMATIVE") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.WEEKEND_EXPLORE,
                    MessageTone.INFORMATIVE,
                    emptyMap(),
                )
                result.title shouldBe "주말 전 포토부스 확인하기"
                result.body shouldBe "가까운 포토부스를 네키 지도에서 확인해보세요."
                result.actualTone shouldBe MessageTone.INFORMATIVE
                result.variableApplied shouldBe false
            }

            test("WEEKEND_EXPLORE FRIENDLY") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.WEEKEND_EXPLORE,
                    MessageTone.FRIENDLY,
                    emptyMap(),
                )
                result.title shouldBe "이번 주말엔 어디서 찍을까요?"
                result.body shouldBe "약속 전에 근처 포토부스를 미리 찾아보세요."
                result.actualTone shouldBe MessageTone.FRIENDLY
                result.variableApplied shouldBe false
            }

            test("WEEKEND_EXPLORE SUGGESTIVE") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.WEEKEND_EXPLORE,
                    MessageTone.SUGGESTIVE,
                    emptyMap(),
                )
                result.title shouldBe "약속 전에 미리 찾아보세요"
                result.body shouldBe "가까운 포토부스를 네키 지도에서 확인해보세요."
                result.actualTone shouldBe MessageTone.SUGGESTIVE
                result.variableApplied shouldBe false
            }

            // HOLIDAY_EXPLORE / INFORMATIVE, FRIENDLY 는 [공휴일명] 이 필요하다 -> 변수 치환/폴백 context 에서 다룬다.
            test("HOLIDAY_EXPLORE SUGGESTIVE") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.HOLIDAY_EXPLORE,
                    MessageTone.SUGGESTIVE,
                    emptyMap(),
                )
                result.title shouldBe "쉬는 날 가기 좋은 포토부스"
                result.body shouldBe "네키 지도에서 가까운 포토부스를 확인해보세요."
                result.actualTone shouldBe MessageTone.SUGGESTIVE
                result.variableApplied shouldBe false
            }
        }

        // 변수 치환 성공 -> variableApplied=true, actualTone=assignedTone
        context("변수 치환 성공") {
            test("WEEKLY_REMINDER SUGGESTIVE 는 최근 업로드 요일을 치환한다") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.WEEKLY_REMINDER,
                    MessageTone.SUGGESTIVE,
                    mapOf(MessageVariable.RECENT_UPLOAD_DAY to "지난 토요일"),
                )
                result.title shouldBe "지난 토요일처럼 오늘도 남겨볼까요?"
                result.body shouldBe "오늘 찍은 사진도 네키에 정리해보세요."
                result.actualTone shouldBe MessageTone.SUGGESTIVE
                result.variableApplied shouldBe true
            }

            test("HOLIDAY_EXPLORE INFORMATIVE 는 공휴일명을 치환한다") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.HOLIDAY_EXPLORE,
                    MessageTone.INFORMATIVE,
                    mapOf(MessageVariable.HOLIDAY_NAME to "어린이날"),
                )
                result.title shouldBe "어린이날 포토부스 확인하기"
                result.body shouldBe "쉬는 날 방문할 포토부스를 네키 지도에서 확인해보세요."
                result.actualTone shouldBe MessageTone.INFORMATIVE
                result.variableApplied shouldBe true
            }

            test("HOLIDAY_EXPLORE FRIENDLY 는 공휴일명을 치환한다 (본문 끝 느낌표 주의)") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.HOLIDAY_EXPLORE,
                    MessageTone.FRIENDLY,
                    mapOf(MessageVariable.HOLIDAY_NAME to "어린이날"),
                )
                result.title shouldBe "어린이날에 약속 있으신가요?"
                result.body shouldBe "약속 전에 근처 포토부스를 미리 확인해보세요!"
                result.actualTone shouldBe MessageTone.FRIENDLY
                result.variableApplied shouldBe true
            }
        }

        // 필수 변수가 없으면 폴백한다(copy-spec 6절 규칙 3).
        // 값이 없는 모든 형태를 다룬다: 키 없음, null, "", "   ".
        context("필수 변수 누락 시 폴백") {
            // WEEKLY_REMINDER + SUGGESTIVE -> WEEKLY_REMINDER.fallbackTone = INFORMATIVE 로 폴백.
            test("WEEKLY_REMINDER SUGGESTIVE 는 키가 없으면 폴백한다") {
                assertWeeklyReminderFallback(emptyMap())
            }

            test("WEEKLY_REMINDER SUGGESTIVE 는 값이 null 이면 폴백한다") {
                assertWeeklyReminderFallback(mapOf(MessageVariable.RECENT_UPLOAD_DAY to null))
            }

            test("WEEKLY_REMINDER SUGGESTIVE 는 값이 빈 문자열이면 폴백한다") {
                assertWeeklyReminderFallback(mapOf(MessageVariable.RECENT_UPLOAD_DAY to ""))
            }

            test("WEEKLY_REMINDER SUGGESTIVE 는 값이 공백이면 폴백한다") {
                assertWeeklyReminderFallback(mapOf(MessageVariable.RECENT_UPLOAD_DAY to "   "))
            }

            // HOLIDAY_EXPLORE + INFORMATIVE -> HOLIDAY_EXPLORE.fallbackTone = SUGGESTIVE 로 폴백.
            test("HOLIDAY_EXPLORE INFORMATIVE 는 키가 없으면 폴백한다") {
                assertHolidayInformativeFallback(emptyMap())
            }

            test("HOLIDAY_EXPLORE INFORMATIVE 는 값이 null 이면 폴백한다") {
                assertHolidayInformativeFallback(mapOf(MessageVariable.HOLIDAY_NAME to null))
            }

            test("HOLIDAY_EXPLORE INFORMATIVE 는 값이 빈 문자열이면 폴백한다") {
                assertHolidayInformativeFallback(mapOf(MessageVariable.HOLIDAY_NAME to ""))
            }

            test("HOLIDAY_EXPLORE INFORMATIVE 는 값이 공백이면 폴백한다") {
                assertHolidayInformativeFallback(mapOf(MessageVariable.HOLIDAY_NAME to "   "))
            }

            // HOLIDAY_EXPLORE + FRIENDLY 도 [공휴일명] 이 필요하다 -> 마찬가지로 SUGGESTIVE 로 폴백해야 한다.
            test("HOLIDAY_EXPLORE FRIENDLY 는 공휴일명이 없으면 SUGGESTIVE 로 폴백한다") {
                val result: RenderedMessage = MessageRenderer.render(
                    NotificationType.HOLIDAY_EXPLORE,
                    MessageTone.FRIENDLY,
                    mapOf(MessageVariable.HOLIDAY_NAME to null),
                )
                result.title shouldBe "쉬는 날 가기 좋은 포토부스"
                result.body shouldBe "네키 지도에서 가까운 포토부스를 확인해보세요."
                result.actualTone shouldBe MessageTone.SUGGESTIVE
                result.variableApplied shouldBe false
            }
        }

        // WEEKEND_EXPLORE 는 variables 맵이 채워져 있어도 변수를 쓰지 않는다.
        context("WEEKEND_EXPLORE 는 변수를 무시한다") {
            test("WEEKEND_EXPLORE 는 어떤 톤에서도 변수를 적용하지 않는다") {
                // 두 변수가 모두 채워진 맵이어도 모든 톤에서 무시되어야 한다.
                val populated = mapOf(
                    MessageVariable.RECENT_UPLOAD_DAY to "지난 토요일",
                    MessageVariable.HOLIDAY_NAME to "어린이날",
                )

                for (tone in MessageTone.entries) {
                    val result: RenderedMessage =
                        MessageRenderer.render(NotificationType.WEEKEND_EXPLORE, tone, populated)

                    withClue("WEEKEND_EXPLORE 는 변수가 없다(copy-spec 3절): tone=$tone") {
                        result.variableApplied shouldBe false
                    }
                    withClue("WEEKEND_EXPLORE 는 폴백이 일어나지 않아야 한다: tone=$tone") {
                        result.actualTone shouldBe tone
                    }

                    val (expectedTitle, expectedBody) = when (tone) {
                        MessageTone.INFORMATIVE -> "주말 전 포토부스 확인하기" to "가까운 포토부스를 네키 지도에서 확인해보세요."
                        MessageTone.FRIENDLY -> "이번 주말엔 어디서 찍을까요?" to "약속 전에 근처 포토부스를 미리 찾아보세요."
                        MessageTone.SUGGESTIVE -> "약속 전에 미리 찾아보세요" to "가까운 포토부스를 네키 지도에서 확인해보세요."
                    }
                    withClue("tone=$tone") {
                        result.title shouldBe expectedTitle
                        result.body shouldBe expectedBody
                    }
                }
            }
        }
    })
