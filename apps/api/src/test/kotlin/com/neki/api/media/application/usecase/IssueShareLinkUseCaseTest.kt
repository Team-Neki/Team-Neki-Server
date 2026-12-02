package com.neki.api.media.application.usecase

import com.neki.api.media.application.IssueShareLinkUseCase
import com.neki.api.media.application.dto.ShareResult
import com.neki.api.media.config.ShareProperties
import com.neki.api.testfixture.aMedia
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.dto.ShareCommand
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.ShareLink
import com.neki.domain.media.service.ShareService
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDateTime

class IssueShareLinkUseCaseTest {

    private lateinit var shareService: ShareService
    private lateinit var useCase: IssueShareLinkUseCase

    private val shareProperties =
        ShareProperties(
            expiration = Duration.ofDays(3),
            cacheMaxAge = Duration.ofHours(1),
            webUrl = "https://share.example.com",
        )
    private val command = ShareCommand.IssueShareLink(userId = 1L, storageKey = "photo-booth/a.jpg")
    private val media =
        aMedia(id = 2L, storageKey = "photo-booth/a.jpg", ownerId = 1L, mediaType = MediaType.PHOTO_BOOTH)

    @BeforeEach
    fun setUp() {
        shareService = mockk()
        useCase = IssueShareLinkUseCase(shareService, shareProperties)
    }

    @Test
    @DisplayName("살아있는 링크가 있으면 설정된 만료 기간으로 연장해 재사용하고 새로 만들지 않는다")
    fun `살아있는 링크가 있으면 만료를 연장해 재사용한다`() {
        // Given
        val existing =
            ShareLink(
                token = "reused",
                userId = 1L,
                storageKey = "photo-booth/a.jpg",
                expiresAt = LocalDateTime.of(2026, 12, 1, 0, 0),
            )
        val renewed =
            ShareLink(
                token = "reused",
                userId = 1L,
                storageKey = "photo-booth/a.jpg",
                expiresAt = LocalDateTime.of(2026, 12, 4, 0, 0),
            )
        every { shareService.getSharableMedia(command) } returns media
        every { shareService.findReusableLink(command, any()) } returns existing
        every { shareService.renewLink(existing, any(), Duration.ofDays(3)) } returns renewed

        // When
        val result: ShareResult.IssueShareLink = useCase.execute(command)

        // Then
        result shouldBe ShareResult.IssueShareLink(token = "reused", expiresAt = renewed.expiresAt)
        verify(exactly = 1) { shareService.renewLink(existing, any(), Duration.ofDays(3)) }
        verify(exactly = 0) { shareService.createLink(any(), any(), any()) }
    }

    @Test
    @DisplayName("살아있는 링크가 없으면 설정된 만료 기간으로 새로 만든다")
    fun `살아있는 링크가 없으면 새로 만든다`() {
        // Given
        val created =
            ShareLink(
                token = "new",
                userId = 1L,
                storageKey = "photo-booth/a.jpg",
                expiresAt = LocalDateTime.of(2026, 12, 1, 0, 0),
            )
        every { shareService.getSharableMedia(command) } returns media
        every { shareService.findReusableLink(command, any()) } returns null
        every { shareService.createLink(command, any(), Duration.ofDays(3)) } returns created

        // When
        val result: ShareResult.IssueShareLink = useCase.execute(command)

        // Then
        result.token shouldBe "new"
        verify(exactly = 1) { shareService.createLink(command, any(), Duration.ofDays(3)) }
        verify(exactly = 0) { shareService.renewLink(any(), any(), any()) }
    }

    @Test
    @DisplayName("공유할 수 없는 media 면 NOT_FOUND 이고 링크를 만들지 않는다")
    fun `공유할 수 없는 media 면 NOT_FOUND`() {
        // Given
        every { shareService.getSharableMedia(command) } throws BusinessException(ResultCode.NOT_FOUND)

        // When
        val ex: BusinessException = shouldThrow<BusinessException> { useCase.execute(command) }

        // Then
        ex.resultCode shouldBe ResultCode.NOT_FOUND
        verify(exactly = 0) { shareService.findReusableLink(any(), any()) }
        verify(exactly = 0) { shareService.createLink(any(), any(), any()) }
    }
}
