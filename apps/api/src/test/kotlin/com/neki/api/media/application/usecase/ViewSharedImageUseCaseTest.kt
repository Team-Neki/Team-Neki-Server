package com.neki.api.media.application.usecase

import com.neki.api.media.application.ViewSharedImageUseCase
import com.neki.api.media.application.dto.ShareResult
import com.neki.api.media.config.ShareProperties
import com.neki.api.testfixture.aMedia
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.client.UserClient
import com.neki.domain.media.dto.ShareQuery
import com.neki.domain.media.external.SharedImageDelivery
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.ShareLink
import com.neki.domain.media.models.SharedImageContent
import com.neki.domain.media.service.ShareService
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDateTime

class ViewSharedImageUseCaseTest {

    private lateinit var shareService: ShareService
    private lateinit var userClient: UserClient
    private lateinit var delivery: SharedImageDelivery
    private lateinit var useCase: ViewSharedImageUseCase

    private val cacheMaxAge: Duration = Duration.ofHours(1)
    private val query = ShareQuery.ViewSharedImage(token = "A".repeat(43))
    private val media: Media =
        aMedia(id = 2L, storageKey = "photo-booth/a.jpg", ownerId = 1L, mediaType = MediaType.PHOTO_BOOTH)
    private val binary = SharedImageContent.Binary(byteArrayOf(1, 2, 3), "image/jpeg")

    @BeforeEach
    fun setUp() {
        shareService = mockk()
        userClient = mockk()
        delivery = mockk()
        useCase = ViewSharedImageUseCase(
            shareService,
            userClient,
            delivery,
            ShareProperties(
                expiration = Duration.ofDays(7),
                cacheMaxAge = cacheMaxAge,
                webUrl = "https://share.example.com",
            ),
        )
    }

    private fun linkOf(expiresAt: LocalDateTime): ShareLink =
        ShareLink(token = query.token, userId = 1L, storageKey = "photo-booth/a.jpg", expiresAt = expiresAt)

    private fun givenLink(expiresAt: LocalDateTime): ShareLink {
        val link: ShareLink = linkOf(expiresAt)
        every { shareService.getViewableLink(query.token, any()) } returns link
        every { userClient.isActiveUser(1L) } returns true
        every { shareService.requireActiveOwner(true) } returns Unit
        every { shareService.getViewableMedia(link) } returns media
        return link
    }

    @Test
    @DisplayName("남은 시간이 cacheMaxAge 보다 길면 maxAge 는 cacheMaxAge")
    fun `남은 시간이 길면 cacheMaxAge`() {
        // Given
        val link: ShareLink = givenLink(LocalDateTime.now().plusDays(3))
        every { delivery.deliver(media, cacheMaxAge) } returns binary

        // When
        val result: ShareResult.ViewSharedImage = useCase.execute(query)

        // Then
        result.maxAge shouldBe cacheMaxAge
        result.expiresAt shouldBe link.expiresAt
        result.content shouldBeSameInstanceAs binary
    }

    @Test
    @DisplayName("남은 시간이 cacheMaxAge 보다 짧으면 maxAge 는 남은 시간이고 전달에도 같은 값을 넘긴다")
    fun `남은 시간이 짧으면 남은 시간`() {
        // Given
        givenLink(LocalDateTime.now().plusMinutes(10))
        val validFor = slot<Duration>()
        every { delivery.deliver(media, capture(validFor)) } returns binary

        // When
        val result: ShareResult.ViewSharedImage = useCase.execute(query)

        // Then
        result.maxAge shouldBeLessThanOrEqualTo Duration.ofMinutes(10)
        result.maxAge shouldBeGreaterThan Duration.ofMinutes(9)
        validFor.captured shouldBe result.maxAge
    }

    @Test
    @DisplayName("Redirect 전달 결과도 그대로 넘긴다")
    fun `Redirect 결과를 그대로 넘긴다`() {
        // Given
        givenLink(LocalDateTime.now().plusDays(1))
        val redirect = SharedImageContent.Redirect("https://cdn.example.com/signed")
        every { delivery.deliver(media, any()) } returns redirect

        // When
        val result: ShareResult.ViewSharedImage = useCase.execute(query)

        // Then
        result.content shouldBe redirect
    }

    @Test
    @DisplayName("사진(media)을 볼 수 없으면 SHARE_EXPIRED 이고 전달하지 않는다")
    fun `media 를 볼 수 없으면 SHARE_EXPIRED`() {
        // Given
        val link: ShareLink = linkOf(LocalDateTime.now().plusDays(1))
        every { shareService.getViewableLink(query.token, any()) } returns link
        every { userClient.isActiveUser(1L) } returns true
        every { shareService.requireActiveOwner(true) } returns Unit
        every { shareService.getViewableMedia(link) } throws BusinessException(ResultCode.SHARE_EXPIRED)

        // When
        val ex: BusinessException = shouldThrow<BusinessException> { useCase.execute(query) }

        // Then
        ex.resultCode shouldBe ResultCode.SHARE_EXPIRED
        verify(exactly = 0) { delivery.deliver(any(), any()) }
    }

    @Test
    @DisplayName("공유한 사용자가 탈퇴했으면 SHARE_EXPIRED 이고 media 를 찾거나 전달하지 않는다")
    fun `탈퇴한 사용자면 SHARE_EXPIRED`() {
        // Given
        val link: ShareLink = linkOf(LocalDateTime.now().plusDays(1))
        every { shareService.getViewableLink(query.token, any()) } returns link
        every { userClient.isActiveUser(1L) } returns false
        every { shareService.requireActiveOwner(false) } throws BusinessException(ResultCode.SHARE_EXPIRED)

        // When
        val ex: BusinessException = shouldThrow<BusinessException> { useCase.execute(query) }

        // Then
        ex.resultCode shouldBe ResultCode.SHARE_EXPIRED
        verify(exactly = 0) { shareService.getViewableMedia(any()) }
        verify(exactly = 0) { delivery.deliver(any(), any()) }
    }

    @Test
    @DisplayName("HEAD 는 같은 검증과 maxAge·만료를 돌려주고 이미지를 전달하지 않는다")
    fun `HEAD 는 이미지를 읽지 않는다`() {
        // Given
        val link: ShareLink = givenLink(LocalDateTime.now().plusDays(3))

        // When
        val result: ShareResult.HeadSharedImage = useCase.execute(ShareQuery.HeadSharedImage(token = query.token))

        // Then
        result shouldBe ShareResult.HeadSharedImage(maxAge = cacheMaxAge, expiresAt = link.expiresAt)
        verify(exactly = 1) { shareService.getViewableMedia(link) }
        verify(exactly = 0) { delivery.deliver(any(), any()) }
    }
}
