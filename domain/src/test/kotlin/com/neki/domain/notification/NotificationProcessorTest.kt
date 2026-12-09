package com.neki.domain.notification

import com.neki.domain.notification.models.MessageTone
import com.neki.domain.notification.models.MessageVariable
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.SendDecision
import com.neki.domain.notification.models.SendTarget
import com.neki.domain.notification.models.SkipReason
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.LocalDate

/**
 * fileName       : NotificationProcessorTest
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : NotificationProcessor 의 (1)중복 -> (2)톤 배정 + 렌더링 순서 판정.
 *   동의 필터는 읽기 쿼리(WHERE push_agreed = true)가 단일 출처로 담당하므로 여기서 다루지 않는다.
 *   분기 전수:
 *    - 중복 -> Skip(ALREADY_SENT)
 *    - 미중복 + 변수 없음 -> Send (기본 문구)
 *    - 미중복 + 변수 있음 -> Send (개인화, variableApplied=true)
 *    - 미중복 + 변수 필요한데 값 없음 -> Send (폴백 톤, variableApplied=false)
 */
class NotificationProcessorTest :
    FunSpec({

        // epochDay 20718 은 3 의 배수라 이 날의 톤은 userId % 3 과 같다. 아래 주석의 userId -> 톤 매핑 기준.
        val businessDate: LocalDate = LocalDate.of(2026, 9, 22)

        fun target(userId: Long, variables: Map<MessageVariable, String?> = emptyMap()) = SendTarget(
            userId = userId,
            fcmToken = "token-$userId",
            variables = variables,
        )

        test("이미 발송됐으면 ALREADY_SENT 로 스킵") {
            val decision: SendDecision = NotificationProcessor.decide(
                target = target(userId = 1L),
                type = NotificationType.WEEKEND_EXPLORE,
                alreadySent = true,
                businessDate = businessDate,
            )
            decision shouldBe SendDecision.Skip(SkipReason.ALREADY_SENT)
        }

        test("미중복 + 변수 없는 알림이면 기본 문구로 발송") {
            // WEEKEND_EXPLORE 는 변수 없음. userId=0 -> INFORMATIVE 톤.
            val decision: SendDecision = NotificationProcessor.decide(
                target = target(userId = 0L),
                type = NotificationType.WEEKEND_EXPLORE,
                alreadySent = false,
                businessDate = businessDate,
            )
            val send: SendDecision.Send = decision.shouldBeInstanceOf<SendDecision.Send>()
            send.message.actualTone shouldBe MessageTone.INFORMATIVE
            send.message.title shouldBe "주말 전 포토부스 확인하기"
            send.message.variableApplied shouldBe false
        }

        test("톤은 businessDate 를 반영한 ToneAssignmentPolicy 와 일치한다") {
            // userId=2, 2026-09-23(epochDay 20719)
            //   -> floorMod(floorMod(2, 3) + floorMod(20719, 3), 3) = floorMod(2 + 1, 3) = 0 -> INFORMATIVE.
            // 같은 userId 라도 businessDate(20718) 기준이면 SUGGESTIVE 였을 값이라, 날짜가 실제로 전달되는지 검증된다.
            val userId = 2L
            val nextDay: LocalDate = businessDate.plusDays(1)
            val decision: SendDecision = NotificationProcessor.decide(
                target = target(userId = userId),
                type = NotificationType.WEEKEND_EXPLORE,
                alreadySent = false,
                businessDate = nextDay,
            )
            val send: SendDecision.Send = decision.shouldBeInstanceOf<SendDecision.Send>()
            send.message.actualTone shouldBe ToneAssignmentPolicy.assign(userId, nextDay)
            send.message.actualTone shouldBe MessageTone.INFORMATIVE
            send.message.title shouldBe "주말 전 포토부스 확인하기"
        }

        test("변수값이 있으면 개인화 문구로 발송") {
            // userId=2 -> SUGGESTIVE. WEEKLY_REMINDER SUGGESTIVE 는 [최근 업로드 요일] 필요.
            val decision: SendDecision = NotificationProcessor.decide(
                target = target(
                    userId = 2L,
                    variables = mapOf(MessageVariable.RECENT_UPLOAD_DAY to "지난 토요일"),
                ),
                type = NotificationType.WEEKLY_REMINDER,
                alreadySent = false,
                businessDate = businessDate,
            )
            val send: SendDecision.Send = decision.shouldBeInstanceOf<SendDecision.Send>()
            send.message.actualTone shouldBe MessageTone.SUGGESTIVE
            send.message.variableApplied shouldBe true
            send.message.title shouldBe "지난 토요일처럼 오늘도 남겨볼까요?"
        }

        test("변수값이 없으면 폴백 톤 기본 문구로 발송") {
            // userId=2 -> SUGGESTIVE 필요변수 없음 -> WEEKLY_REMINDER 폴백 톤 INFORMATIVE.
            val decision: SendDecision = NotificationProcessor.decide(
                target = target(userId = 2L, variables = emptyMap()),
                type = NotificationType.WEEKLY_REMINDER,
                alreadySent = false,
                businessDate = businessDate,
            )
            val send: SendDecision.Send = decision.shouldBeInstanceOf<SendDecision.Send>()
            send.message.actualTone shouldBe MessageTone.INFORMATIVE
            send.message.variableApplied shouldBe false
            send.message.title shouldBe "일주일 전 사진이 있어요"
        }
    })
