package com.neki.domain.notification

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

/**
 * fileName       : RecentUploadDayLabelTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : RecentUploadDayLabel 의 요일 라벨 검증
 */
class RecentUploadDayLabelTest :
    FunSpec({

        context("of") {
            test("2026-06-15(월) ~ 06-21(일) 은 요일마다 '지난 X요일' 이다") {
                val expected: List<String> = listOf(
                    "지난 월요일",
                    "지난 화요일",
                    "지난 수요일",
                    "지난 목요일",
                    "지난 금요일",
                    "지난 토요일",
                    "지난 일요일",
                )
                val labels: List<String> = (0L..6L).map { offset: Long ->
                    RecentUploadDayLabel.of(LocalDate.of(2026, 6, 15).plusDays(offset))
                }

                labels shouldBe expected
            }

            test("2026-06-11 은 '지난 목요일' 이다") {
                RecentUploadDayLabel.of(LocalDate.of(2026, 6, 11)) shouldBe "지난 목요일"
            }
        }
    })
