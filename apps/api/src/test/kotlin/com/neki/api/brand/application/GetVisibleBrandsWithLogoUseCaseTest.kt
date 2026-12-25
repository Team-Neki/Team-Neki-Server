package com.neki.api.brand.application

import com.neki.api.testfixture.aBrand
import com.neki.domain.brand.client.MediaClient
import com.neki.domain.brand.models.MediaMetadata
import com.neki.domain.brand.repository.BrandRepository
import com.neki.domain.brand.service.BrandService
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify

/**
 * fileName       : GetVisibleBrandsWithLogoUseCaseTest
 * description    : GetVisibleBrandsWithLogoUseCase 단위 테스트
 */
class GetVisibleBrandsWithLogoUseCaseTest :
    FunSpec({

        lateinit var brandRepository: BrandRepository
        lateinit var mediaClient: MediaClient
        lateinit var useCase: GetVisibleBrandsWithLogoUseCase

        beforeTest {
            brandRepository = mockk()
            mediaClient = mockk()
            useCase = GetVisibleBrandsWithLogoUseCase(
                BrandService(brandRepository),
                mediaClient,
            )
        }

        test("정상 조회 - 브랜드 목록과 미디어 storageKey가 올바르게 매핑된다") {
            // Given
            val brand1 = aBrand(id = 1L, name = "인생네컷", code = "lifefour", mediaId = 10L)
            val brand2 = aBrand(id = 2L, name = "하루필름", code = "harufilm", mediaId = 20L)
            val brands = listOf(brand1, brand2)

            val metadata1 =
                MediaMetadata(mediaId = 10L, storageKey = "brand/lifefour.jpg", contentType = "image/jpeg")
            val metadata2 =
                MediaMetadata(mediaId = 20L, storageKey = "brand/harufilm.jpg", contentType = "image/jpeg")

            every { brandRepository.findAll() } returns brands
            every { mediaClient.getMediaMetadata(listOf(10L, 20L)) } returns listOf(metadata1, metadata2)

            // When
            val results = useCase.execute()

            // Then
            results shouldHaveSize 2
            results[0].id shouldBe 1L
            results[0].name shouldBe "인생네컷"
            results[0].code shouldBe "lifefour"
            results[0].logoStorageKey shouldBe "brand/lifefour.jpg"
            results[1].id shouldBe 2L
            results[1].name shouldBe "하루필름"
            results[1].code shouldBe "harufilm"
            results[1].logoStorageKey shouldBe "brand/harufilm.jpg"

            verify(exactly = 1) { brandRepository.findAll() }
            verify(exactly = 1) { mediaClient.getMediaMetadata(listOf(10L, 20L)) }
        }

        test("미디어 없는 브랜드 - mediaId가 null이면 storageKey가 null로 처리된다") {
            // Given
            val brandWithMedia = aBrand(id = 1L, name = "인생네컷", code = "lifefour", mediaId = 10L)
            val brandWithoutMedia = aBrand(id = 2L, name = "하루필름", code = "harufilm", mediaId = null)

            every { brandRepository.findAll() } returns listOf(brandWithMedia, brandWithoutMedia)
            every { mediaClient.getMediaMetadata(listOf(10L)) } returns listOf(
                MediaMetadata(mediaId = 10L, storageKey = "brand/lifefour.jpg", contentType = "image/jpeg"),
            )

            // When
            val results = useCase.execute()

            // Then
            results shouldHaveSize 2
            results[0].logoStorageKey shouldBe "brand/lifefour.jpg"
            results[1].logoStorageKey shouldBe null
        }

        test("모든 브랜드 mediaId null - mediaClient에 빈 리스트 전달 후 모든 storageKey가 null이다") {
            // Given
            val brand1 = aBrand(id = 1L, name = "인생네컷", code = "lifefour", mediaId = null)
            val brand2 = aBrand(id = 2L, name = "하루필름", code = "harufilm", mediaId = null)

            every { brandRepository.findAll() } returns listOf(brand1, brand2)
            every { mediaClient.getMediaMetadata(emptyList()) } returns emptyList()

            // When
            val results = useCase.execute()

            // Then
            results shouldHaveSize 2
            results[0].logoStorageKey shouldBe null
            results[1].logoStorageKey shouldBe null

            verify(exactly = 1) { mediaClient.getMediaMetadata(emptyList()) }
        }

        test("미디어 부분 조회 실패 - 5개 브랜드 중 2개 미디어 미존재 시 해당 브랜드 storageKey가 null이다") {
            // Given
            val brands = (1L..5L).map { id ->
                aBrand(id = id, name = "브랜드$id", code = "brand$id", mediaId = id * 10L)
            }
            val mediaIds = brands.mapNotNull { it.mediaId }

            // 3개만 metadata 반환 (40L, 50L은 미존재)
            val availableMetadataList = listOf(
                MediaMetadata(mediaId = 10L, storageKey = "brand/brand1.jpg", contentType = "image/jpeg"),
                MediaMetadata(mediaId = 20L, storageKey = "brand/brand2.jpg", contentType = "image/jpeg"),
                MediaMetadata(mediaId = 30L, storageKey = "brand/brand3.jpg", contentType = "image/jpeg"),
            )

            every { brandRepository.findAll() } returns brands
            every { mediaClient.getMediaMetadata(mediaIds) } returns availableMetadataList

            // When
            val results = useCase.execute()

            // Then
            results shouldHaveSize 5
            results[0].logoStorageKey shouldBe "brand/brand1.jpg"
            results[1].logoStorageKey shouldBe "brand/brand2.jpg"
            results[2].logoStorageKey shouldBe "brand/brand3.jpg"
            results[3].logoStorageKey shouldBe null // mediaId 40L 미존재
            results[4].logoStorageKey shouldBe null // mediaId 50L 미존재
        }

        test("숨김 브랜드는 빠진다") {
            // Given
            val visible = aBrand(id = 1L, name = "인생네컷", code = "lifefour", mediaId = null)
            val hidden = aBrand(id = 2L, name = "하루필름", code = "harufilm", mediaId = 20L, exposeToMap = false)

            every { brandRepository.findAll() } returns listOf(visible, hidden)
            every { mediaClient.getMediaMetadata(emptyList()) } returns emptyList()

            // When
            val results = useCase.execute()

            // Then
            results.map { it.id } shouldBe listOf(1L)
        }
    })
