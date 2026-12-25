package com.neki.api.map.application.usecase

import com.neki.api.map.application.GetBrandUseCase
import com.neki.api.map.application.dto.MapResult
import com.neki.domain.map.client.BrandClient
import com.neki.domain.map.dto.MapQuery
import com.neki.domain.map.models.MapBrand
import com.neki.domain.map.models.MapBrandWithLogo
import com.neki.domain.map.repository.UserBrandOrderRepository
import com.neki.domain.map.service.BrandOrderService
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk

/**
 * fileName       : GetBrandUseCaseTest
 * description    : GetBrandUseCase 단위 테스트. 로고 조회는 GetVisibleBrandsWithLogoUseCaseTest 가 확인한다
 */
class GetBrandUseCaseTest :
    FunSpec({

        test("brand 도메인의 노출 브랜드를 사용자가 정한 순서로 돌려주고, 순서에만 남은 브랜드는 넣지 않는다") {
            // Given: 9L 은 순서를 저장한 뒤 숨겨진 브랜드다
            val userId = 1L
            val brandClient: BrandClient = mockk()
            val userBrandOrderRepository: UserBrandOrderRepository = mockk()
            every { brandClient.findVisibleBrandsWithLogo() } returns listOf(
                MapBrandWithLogo(MapBrand(id = 1L, name = "인생네컷", code = "lifefour"), "brand/lifefour.jpg"),
                MapBrandWithLogo(MapBrand(id = 2L, name = "하루필름", code = "harufilm"), null),
            )
            every { userBrandOrderRepository.findSortOrderMapByUserId(userId) } returns mapOf(9L to 0, 2L to 1, 1L to 2)

            // When
            val results: List<MapResult.GetBrand> =
                GetBrandUseCase(BrandOrderService(userBrandOrderRepository), brandClient)
                    .execute(MapQuery.GetBrand(userId))

            // Then
            results shouldBe listOf(
                MapResult.GetBrand(id = 2L, name = "하루필름", code = "harufilm", storageKey = null),
                MapResult.GetBrand(id = 1L, name = "인생네컷", code = "lifefour", storageKey = "brand/lifefour.jpg"),
            )
        }
    })
