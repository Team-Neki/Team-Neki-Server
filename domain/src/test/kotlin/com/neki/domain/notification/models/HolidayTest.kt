package com.neki.domain.notification.models

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

/**
 * fileName       : HolidayTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : Holiday.notifyDate(= date + notifyOffsetDays) 계산 검증
 */
class HolidayTest :
    FunSpec({

        fun holiday(date: LocalDate, offset: Int): Holiday =
            Holiday(date = date, name = "공휴일", notifyOffsetDays = offset)

        context("notifyDate") {
            test("offset 0 이면 공휴일 당일이다") {
                holiday(LocalDate.of(2026, 10, 9), 0).notifyDate shouldBe LocalDate.of(2026, 10, 9)
            }

            test("offset -1 이면 전날이다") {
                holiday(LocalDate.of(2026, 12, 25), -1).notifyDate shouldBe LocalDate.of(2026, 12, 24)
            }

            test("offset +1 이면 다음 날이다") {
                holiday(LocalDate.of(2026, 12, 25), 1).notifyDate shouldBe LocalDate.of(2026, 12, 26)
            }

            test("월 경계를 넘으면 이전 달 말일이다") {
                holiday(LocalDate.of(2027, 3, 1), -1).notifyDate shouldBe LocalDate.of(2027, 2, 28)
            }

            test("연 경계를 넘으면 전년 12월 31일이다") {
                holiday(LocalDate.of(2027, 1, 1), -1).notifyDate shouldBe LocalDate.of(2026, 12, 31)
            }

            test("offset 을 생략하면 0 이다") {
                Holiday(date = LocalDate.of(2026, 7, 17), name = "제헌절").notifyDate shouldBe
                    LocalDate.of(2026, 7, 17)
            }
        }
    })
