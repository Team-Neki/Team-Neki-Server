package com.neki.api.media.application.usecase

import com.neki.api.media.application.CopySharedMediaUseCase
import com.neki.api.media.application.dto.ShareResult
import com.neki.api.testfixture.aMedia
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.client.UserClient
import com.neki.domain.media.dto.ShareCommand
import com.neki.domain.media.models.Media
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
import java.time.LocalDateTime

class CopySharedMediaUseCaseTest {

    private lateinit var shareService: ShareService
    private lateinit var userClient: UserClient
    private lateinit var useCase: CopySharedMediaUseCase

    private val command = ShareCommand.CopySharedMedia(userId = 9L, token = "A".repeat(43))
    private val link = ShareLink(
        token = command.token,
        userId = 1L,
        storageKey = "photo-booth/a.jpg",
        expiresAt = LocalDateTime.now().plusDays(1),
    )
    private val source: Media =
        aMedia(id = 2L, storageKey = "photo-booth/a.jpg", ownerId = 1L, mediaType = MediaType.PHOTO_BOOTH)
    private val copy: Media =
        aMedia(id = 30L, storageKey = "photo-booth/a.jpg", ownerId = 9L, mediaType = MediaType.PHOTO_BOOTH)

    @BeforeEach
    fun setUp() {
        shareService = mockk()
        userClient = mockk()
        useCase = CopySharedMediaUseCase(shareService, userClient)
    }

    @Test
    @DisplayName("토큰·공유자·원본을 확인한 뒤 받은 사람 media id 를 돌려준다")
    fun `정상 흐름`() {
        // Given
        every { shareService.getViewableLink(command.token, any()) } returns link
        every { userClient.isActiveUser(1L) } returns true
        every { shareService.requireActiveOwner(true) } returns Unit
        every { shareService.getSavableMedia(link) } returns source
        every { shareService.copyForReceiver(command, source) } returns copy

        // When
        val result: ShareResult.CopySharedMedia = useCase.execute(command)

        // Then
        result.mediaId shouldBe 30L
        verify(exactly = 1) { shareService.copyForReceiver(command, source) }
    }

    @Test
    @DisplayName("공유자가 탈퇴했으면 410 이고 원본 media 를 조회하지 않는다")
    fun `탈퇴한 공유자`() {
        // Given
        every { shareService.getViewableLink(command.token, any()) } returns link
        every { userClient.isActiveUser(1L) } returns false
        every { shareService.requireActiveOwner(false) } throws BusinessException(ResultCode.SHARE_EXPIRED)

        // When
        val ex: BusinessException = shouldThrow<BusinessException> { useCase.execute(command) }

        // Then
        ex.resultCode shouldBe ResultCode.SHARE_EXPIRED
        verify(exactly = 0) { shareService.getSavableMedia(any()) }
        verify(exactly = 0) { shareService.copyForReceiver(any(), any()) }
    }

    @Test
    @DisplayName("토큰이 없으면 404 이고 이후 단계를 호출하지 않는다")
    fun `없는 토큰`() {
        // Given
        every { shareService.getViewableLink(command.token, any()) } throws
            BusinessException(ResultCode.SHARE_NOT_FOUND)

        // When
        val ex: BusinessException = shouldThrow<BusinessException> { useCase.execute(command) }

        // Then
        ex.resultCode shouldBe ResultCode.SHARE_NOT_FOUND
        verify(exactly = 0) { userClient.isActiveUser(any()) }
        verify(exactly = 0) { shareService.getSavableMedia(any()) }
        verify(exactly = 0) { shareService.copyForReceiver(any(), any()) }
    }
}
