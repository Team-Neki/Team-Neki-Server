package com.neki.domain.media.service

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.dto.MediaQuery
import com.neki.domain.media.external.MediaStorage
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.repository.MediaRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk

/**
 * fileName       : MediaServiceTest
 * author         : darren
 * date           : 2026. 12. 5.
 * description    : MediaService.getMediaIds 단위 테스트 (공유 저장 복사본인 비 관리자 PHOTO_BOOTH 행은 보지 않는다)
 */
class MediaServiceTest :
    FunSpec({

        val mediaRepository = mockk<MediaRepository>()
        val mediaStorage = mockk<MediaStorage>()
        val mediaService = MediaService(mediaRepository, mediaStorage)

        beforeTest { clearMocks(mediaRepository, mediaStorage) }

        fun media(
            id: Long,
            storageKey: String,
            adminManaged: Boolean,
            mediaType: MediaType = MediaType.PHOTO_BOOTH,
        ): Media = Media(
            id = id,
            storageKey = storageKey,
            ownerId = id,
            mediaType = mediaType,
            status = MediaStatus.UPLOADED,
            contentType = "image/jpeg",
            adminManaged = adminManaged,
        )

        test("getMediaIds - 같은 key 의 비 관리자 PHOTO_BOOTH 행(공유 저장 복사본)은 빼고 관리자 행 id 를 돌려준다") {
            // Given
            val key = "pose/a.png"
            every { mediaRepository.getMediasByStorageKeys(listOf(key)) } returns listOf(
                media(id = 1L, storageKey = key, adminManaged = false),
                media(id = 2L, storageKey = key, adminManaged = true, mediaType = MediaType.POSE),
                media(id = 3L, storageKey = key, adminManaged = false),
            )

            // When
            val result: Map<String, Long> = mediaService.getMediaIds(MediaQuery.GetMediaIds(listOf(key)))

            // Then
            result shouldBe mapOf(key to 2L)
        }

        test("getMediaIds - 관리자 표시가 없는 기존 로고는 그대로 찾는다") {
            // Given
            val key = "logo/legacy.png"
            every { mediaRepository.getMediasByStorageKeys(listOf(key)) } returns listOf(
                media(id = 5L, storageKey = key, adminManaged = false, mediaType = MediaType.LOGO),
            )

            // When
            val result: Map<String, Long> = mediaService.getMediaIds(MediaQuery.GetMediaIds(listOf(key)))

            // Then
            result shouldBe mapOf(key to 5L)
        }

        test("getMediaIds - 비 관리자 PHOTO_BOOTH 행만 있는 key 가 있으면 UPLOAD_FAILED") {
            // Given
            val adminKey = "pose/a.png"
            val userKey = "photo-booth/b.jpg"
            every { mediaRepository.getMediasByStorageKeys(listOf(adminKey, userKey)) } returns listOf(
                media(id = 1L, storageKey = adminKey, adminManaged = true, mediaType = MediaType.POSE),
                media(id = 2L, storageKey = userKey, adminManaged = false),
            )

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                mediaService.getMediaIds(MediaQuery.GetMediaIds(listOf(adminKey, userKey)))
            }

            // Then
            ex.resultCode shouldBe ResultCode.UPLOAD_FAILED
        }
    })
