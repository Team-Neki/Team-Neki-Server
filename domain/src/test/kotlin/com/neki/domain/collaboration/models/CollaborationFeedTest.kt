package com.neki.domain.collaboration.models

import com.neki.core.domain.vo.Page
import com.neki.core.domain.vo.Pagination
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

/**
 * fileName       : CollaborationFeedTest
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 상태·NEW 판정과 목록·칩·배너 규칙 단위 테스트. 기준은 기획 "8-2 · 콜라보 프레임"
 */
class CollaborationFeedTest :
    FunSpec({

        val today: LocalDate = LocalDate.of(2026, 12, 26)
        val photoism = CollaborationBrand(id = 1, name = "포토이즘", logoStorageKey = null)
        val lifeFourCuts = CollaborationBrand(id = 2, name = "인생네컷", logoStorageKey = null)
        val photoGray = CollaborationBrand(id = 3, name = "포토그레이", logoStorageKey = null)

        fun collaboration(
            id: Long,
            brandId: Long = 1,
            start: LocalDate? = null,
            end: LocalDate? = null,
            firstObserved: LocalDate = today,
            created: LocalDate = firstObserved,
            published: LocalDate? = null,
            adminPeriodOverride: Boolean = false,
            adminStart: LocalDate? = null,
            adminEnd: LocalDate? = null,
        ): Collaboration = Collaboration(
            id = id,
            brandId = brandId,
            sourceType = CollaborationSourceType.INSTAGRAM,
            sourceUrl = "https://example.com/$id",
            title = "콜라보 $id",
            excerpt = null,
            startOn = start,
            endOn = end,
            publishedOn = published,
            firstObservedAt = firstObserved.atTime(10, 0),
            createdAt = created.atTime(23, 0),
            adminPeriodOverride = adminPeriodOverride,
            adminStartOn = adminStart,
            adminEndOn = adminEnd,
        )

        fun feed(vararg collaborations: Collaboration): CollaborationFeed =
            CollaborationFeed(collaborations.toList(), listOf(photoism, lifeFourCuts, photoGray), today)

        fun CollaborationFeed.ids(filter: CollaborationFilter = CollaborationFilter()): List<Long> =
            page(filter, Pagination(page = 0, size = 100)).items.map { it.id }

        test("상태 - 시작일 당일부터 종료일 당일까지 진행 중이다") {
            collaboration(1, start = today.plusDays(1)).statusOn(today) shouldBe CollaborationStatus.UPCOMING
            collaboration(1, start = today, end = today).statusOn(today) shouldBe CollaborationStatus.ONGOING
            collaboration(1, start = null, end = today.minusDays(1)).statusOn(today) shouldBe CollaborationStatus.END
            collaboration(1).statusOn(today) shouldBe CollaborationStatus.ONGOING
        }

        test("상태 - 종료일을 모르면 처음 수집한 날부터 30일째까지 진행 중이고 종료일은 null 이다") {
            val day30: Collaboration = collaboration(1, firstObserved = today.minusDays(29))
            val day31: Collaboration = collaboration(2, firstObserved = today.minusDays(30))

            day30.statusOn(today) shouldBe CollaborationStatus.ONGOING
            day31.statusOn(today) shouldBe CollaborationStatus.END
            day31.endDate shouldBe null
        }

        test("상태 - 종료일 없이 오래전에 수집한 예정 콜라보는 시작하자마자 끝나지 않는다") {
            collaboration(1, start = today, firstObserved = today.minusDays(60))
                .statusOn(today) shouldBe CollaborationStatus.ONGOING
        }

        test("상태 - 관리자 기간이 있으면 그 기간을 쓰고 종료일 없음은 끝나지 않는다") {
            val always: Collaboration = collaboration(
                1,
                end = today.minusDays(10),
                firstObserved = today.minusDays(300),
                adminPeriodOverride = true,
            )
            val closed: Collaboration = collaboration(
                2,
                end = today.plusDays(10),
                adminPeriodOverride = true,
                adminEnd = today.minusDays(1),
            )

            always.statusOn(today) shouldBe CollaborationStatus.ONGOING
            closed.statusOn(today) shouldBe CollaborationStatus.END
        }

        test("NEW - 처음 노출된 날부터 3일째까지다") {
            collaboration(1, created = today.minusDays(2)).isNewOn(today) shouldBe true
            collaboration(1, created = today.minusDays(3)).isNewOn(today) shouldBe false
        }

        test("목록 - 상태와 상관없이 수집일 최신순, 오픈일 빠른 순(모르면 뒤), 브랜드 이름순, ID 순이다") {
            feed(
                collaboration(1, start = today.minusDays(5), firstObserved = today.minusDays(1)),
                collaboration(2),
                collaboration(3, brandId = 1, start = today),
                collaboration(4, brandId = 2, start = today),
                collaboration(5, brandId = 2, start = today),
                collaboration(6, start = today.minusDays(9), end = today.minusDays(3)),
            ).ids() shouldBe listOf(6L, 4L, 5L, 3L, 2L, 1L)
        }

        test("목록 - 필터끼리는 AND, 한 필터 안은 OR 이고 모르는 브랜드는 뺀다") {
            val feed: CollaborationFeed = feed(
                collaboration(1, brandId = 1),
                collaboration(2, brandId = 2),
                collaboration(3, brandId = 3),
                collaboration(4, brandId = 1, end = today.minusDays(1)),
                collaboration(5, brandId = 2),
                collaboration(6, brandId = 99),
            )

            feed.ids(
                CollaborationFilter(
                    brandIds = setOf(1, 2),
                    statuses = setOf(CollaborationStatus.ONGOING, CollaborationStatus.UPCOMING),
                    excludeIds = setOf(5),
                ),
            ) shouldBe listOf(2L, 1L)
            feed.ids().contains(6L) shouldBe false
        }

        test("목록 - 페이지를 나누고 마지막 페이지면 hasNext 가 false 다") {
            val feed: CollaborationFeed = feed(*(1L..5L).map { collaboration(it) }.toTypedArray())

            val first: Page<Collaboration> = feed.page(CollaborationFilter(), Pagination(page = 0, size = 2))
            val last: Page<Collaboration> = feed.page(CollaborationFilter(), Pagination(page = 2, size = 2))

            first.items.map { it.id } shouldBe listOf(1L, 2L)
            first.hasNext shouldBe true
            last.items.map { it.id } shouldBe listOf(5L)
            last.hasNext shouldBe false
        }

        test("칩 - 상태 필터에 맞는 콜라보가 있는 브랜드만 지도 순서로 담고, 브랜드를 골라도 칩은 남는다") {
            val feed: CollaborationFeed = feed(
                collaboration(1, brandId = 2),
                collaboration(2, brandId = 1),
                collaboration(3, brandId = 3, end = today.minusDays(1)),
            )
            val exposed: Set<CollaborationStatus> = setOf(CollaborationStatus.ONGOING, CollaborationStatus.UPCOMING)

            feed.brandCounts(CollaborationFilter()).toList() shouldBe
                listOf(photoism to 1, lifeFourCuts to 1, photoGray to 1)
            feed.brandCounts(CollaborationFilter(brandIds = setOf(1), statuses = exposed)).toList() shouldBe
                listOf(photoism to 1, lifeFourCuts to 0)
            feed.statusCounts(CollaborationFilter()).toList() shouldBe listOf(
                CollaborationStatus.ONGOING to 2,
                CollaborationStatus.UPCOMING to 0,
                CollaborationStatus.END to 1,
            )
        }

        test("배너 - 최근 7일 안에 시작한 진행 중 콜라보는 3개를 넘어도 모두 나온다") {
            feed(
                collaboration(1, start = today.minusDays(6)),
                collaboration(2, start = today),
                collaboration(3, start = today.minusDays(1), published = today.minusDays(9)),
                collaboration(4, start = today.minusDays(1), published = today.minusDays(2)),
                collaboration(5, start = today.minusDays(7)),
                collaboration(6, start = today.plusDays(1)),
                collaboration(7, start = today.minusDays(1), end = today.minusDays(1)),
            ).banners().map { it.id } shouldBe listOf(2L, 4L, 3L, 1L)
        }

        test("배너 - 3개가 안 되면 진행 중으로만 채우고, 시작일을 모르면 처음 수집한 날로 본다") {
            feed(
                collaboration(1, start = today.minusDays(40), end = today.plusDays(5)),
                collaboration(2, start = null, firstObserved = today.minusDays(10)),
                collaboration(3, start = today.minusDays(20), end = today.plusDays(5)),
                collaboration(4, start = today.minusDays(60), end = today.plusDays(5)),
                collaboration(5, start = today.plusDays(1)),
            ).banners().map { it.id } shouldBe listOf(2L, 3L, 1L)

            feed(collaboration(1, start = today.plusDays(1))).banners() shouldBe emptyList()
        }
    })
