package com.neki.api.photo.application.usecase

import com.neki.api.photo.application.SaveSharedPhotoUseCase
import com.neki.api.testfixture.FakeTransactionRunner
import com.neki.api.testfixture.aFolder
import com.neki.api.testfixture.aPhotoImage
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.photo.client.MediaClient
import com.neki.domain.photo.dto.PhotoImageCommand
import com.neki.domain.photo.models.PhotoImage
import com.neki.domain.photo.models.UploadMethod
import com.neki.domain.photo.repository.FolderRepository
import com.neki.domain.photo.repository.PhotoImageFolderRepository
import com.neki.domain.photo.repository.PhotoImageRepository
import com.neki.domain.photo.service.FolderService
import com.neki.domain.photo.service.PhotoService
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class SaveSharedPhotoUseCaseTest {

    private lateinit var mediaClient: MediaClient
    private lateinit var photoImageRepository: PhotoImageRepository
    private lateinit var photoImageFolderRepository: PhotoImageFolderRepository
    private lateinit var folderRepository: FolderRepository
    private lateinit var useCase: SaveSharedPhotoUseCase

    private val token: String = "A".repeat(43)

    @BeforeEach
    fun setUp() {
        mediaClient = mockk()
        photoImageRepository = mockk()
        photoImageFolderRepository = mockk()
        folderRepository = mockk()
        useCase = SaveSharedPhotoUseCase(
            PhotoService(photoImageRepository),
            FolderService(folderRepository, photoImageFolderRepository),
            mediaClient,
            FakeTransactionRunner(),
        )
    }

    @Test
    @DisplayName("새로 저장하면 SHARE 사진을 만들고 지정한 폴더에 담는다")
    fun `정상 저장`() {
        // Given
        val command = PhotoImageCommand.SaveSharedPhoto(userId = 9L, token = token, folderId = 3L)
        val saved = slot<List<PhotoImage>>()
        every { folderRepository.getOwnedFolder(9L, 3L) } returns aFolder(id = 3L, userId = 9L)
        every { mediaClient.copySharedMedia(9L, token) } returns 30L
        every { photoImageRepository.existsOwnedPhotoByMediaId(9L, 30L) } returns false
        every { photoImageRepository.saveAll(capture(saved)) } returns
            listOf(aPhotoImage(id = 100L, userId = 9L, mediaId = 30L))
        every { photoImageFolderRepository.saveAll(listOf(100L), 3L) } just Runs

        // When
        useCase.execute(command)

        // Then
        saved.captured.single().mediaId shouldBe 30L
        saved.captured.single().userId shouldBe 9L
        saved.captured.single().uploadMethod shouldBe UploadMethod.SHARE
        verify(exactly = 1) { photoImageFolderRepository.saveAll(listOf(100L), 3L) }
    }

    @Test
    @DisplayName("폴더 검증에 실패하면 media 를 확보하지 않는다")
    fun `폴더 검증 실패`() {
        // Given
        val command = PhotoImageCommand.SaveSharedPhoto(userId = 9L, token = token, folderId = 3L)
        every { folderRepository.getOwnedFolder(9L, 3L) } returns null

        // When
        val ex: BusinessException = shouldThrow<BusinessException> { useCase.execute(command) }

        // Then
        ex.resultCode shouldBe ResultCode.NOT_FOUND
        verify(exactly = 0) { mediaClient.copySharedMedia(any(), any()) }
    }

    @Test
    @DisplayName("이미 저장한 사진이면 저장하지 않고 성공한다")
    fun `이미 저장됨`() {
        // Given
        val command = PhotoImageCommand.SaveSharedPhoto(userId = 9L, token = token, folderId = null)
        every { mediaClient.copySharedMedia(9L, token) } returns 30L
        every { photoImageRepository.existsOwnedPhotoByMediaId(9L, 30L) } returns true

        // When
        useCase.execute(command)

        // Then
        verify(exactly = 0) { photoImageRepository.saveAll(any()) }
    }

    @Test
    @DisplayName("동시 요청이 먼저 저장해 ALREADY_REQUEST 가 나면 성공으로 처리한다")
    fun `동시 요청 ALREADY_REQUEST`() {
        // Given
        val command = PhotoImageCommand.SaveSharedPhoto(userId = 9L, token = token, folderId = null)
        every { mediaClient.copySharedMedia(9L, token) } returns 30L
        every { photoImageRepository.existsOwnedPhotoByMediaId(9L, 30L) } returns false
        every { photoImageRepository.saveAll(any()) } throws BusinessException(ResultCode.ALREADY_REQUEST)

        // When
        useCase.execute(command)

        // Then
        verify(exactly = 1) { photoImageRepository.saveAll(any()) }
    }

    @Test
    @DisplayName("media 확보 실패(410 등)와 그 밖의 저장 예외는 그대로 전파한다")
    fun `그 밖의 예외 전파`() {
        // Given
        val command = PhotoImageCommand.SaveSharedPhoto(userId = 9L, token = token, folderId = null)
        every { mediaClient.copySharedMedia(9L, token) } throws BusinessException(ResultCode.SHARE_EXPIRED)

        // When
        val gone: BusinessException = shouldThrow<BusinessException> { useCase.execute(command) }

        // Then
        gone.resultCode shouldBe ResultCode.SHARE_EXPIRED
        verify(exactly = 0) { photoImageRepository.saveAll(any()) }

        // Given
        every { mediaClient.copySharedMedia(9L, token) } returns 30L
        every { photoImageRepository.existsOwnedPhotoByMediaId(9L, 30L) } returns false
        every { photoImageRepository.saveAll(any()) } throws BusinessException(ResultCode.ERROR)

        // When
        val error: BusinessException = shouldThrow<BusinessException> { useCase.execute(command) }

        // Then
        error.resultCode shouldBe ResultCode.ERROR
    }
}
