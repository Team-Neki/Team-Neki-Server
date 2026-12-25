package com.neki.domain.media.service

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.dto.ShareCommand
import com.neki.domain.media.external.ShareTokenGenerator
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.ShareLink
import com.neki.domain.media.repository.MediaRepository
import com.neki.domain.media.repository.ShareLinkRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.time.Duration
import java.time.LocalDateTime

/**
 * fileName       : ShareServiceTest
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : ShareService 발급·조회 판정(404/410)·공유 저장 복제 단위 테스트
 */
private const val STORAGE_KEY = "photo-booth/a.jpg"

class ShareServiceTest :
    FunSpec({

        val shareLinkRepository = mockk<ShareLinkRepository>()
        val mediaRepository = mockk<MediaRepository>()
        val tokenGenerator = mockk<ShareTokenGenerator>()
        val shareService = ShareService(shareLinkRepository, mediaRepository, tokenGenerator)

        val now: LocalDateTime = LocalDateTime.of(2026, 11, 26, 12, 0, 0)
        val validToken: String = "A".repeat(43)

        beforeTest { clearMocks(shareLinkRepository, mediaRepository, tokenGenerator) }

        fun link(expiresAt: LocalDateTime): ShareLink =
            ShareLink(token = validToken, userId = 1L, storageKey = STORAGE_KEY, expiresAt = expiresAt)

        fun media(type: MediaType = MediaType.PHOTO_BOOTH): Media = Media(
            id = 2L,
            storageKey = STORAGE_KEY,
            ownerId = 1L,
            mediaType = type,
            status = MediaStatus.UPLOADED,
            contentType = "image/jpeg",
        )

        test("getViewableLink - 형식이 틀린 토큰은 DB 를 조회하지 않고 SHARE_NOT_FOUND") {
            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.getViewableLink("abc", now)
            }

            // Then
            ex.resultCode shouldBe ResultCode.SHARE_NOT_FOUND
            verify(exactly = 0) { shareLinkRepository.getByToken(any()) }
        }

        test("getViewableLink - 없는 토큰은 SHARE_NOT_FOUND") {
            // Given
            every { shareLinkRepository.getByToken(validToken) } returns null

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.getViewableLink(validToken, now)
            }

            // Then
            ex.resultCode shouldBe ResultCode.SHARE_NOT_FOUND
        }

        test("getViewableLink - 만료 시각과 같으면 SHARE_EXPIRED") {
            // Given
            every { shareLinkRepository.getByToken(validToken) } returns link(expiresAt = now)

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.getViewableLink(validToken, now)
            }

            // Then
            ex.resultCode shouldBe ResultCode.SHARE_EXPIRED
        }

        test("getViewableLink - 만료 전이면 링크를 돌려준다") {
            // Given
            val alive: ShareLink = link(expiresAt = now.plusSeconds(1))
            every { shareLinkRepository.getByToken(validToken) } returns alive

            // When
            val result: ShareLink = shareService.getViewableLink(validToken, now)

            // Then
            result shouldBeSameInstanceAs alive
        }

        test("getViewableMedia - 링크 소유자·스토리지 키의 UPLOADED media 가 없으면(사진 삭제 등) SHARE_EXPIRED") {
            // Given
            every { mediaRepository.getActiveMediaByStorageKey(ownerId = 1L, storageKey = STORAGE_KEY) } returns null

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.getViewableMedia(link(expiresAt = now.plusDays(1)))
            }

            // Then
            ex.resultCode shouldBe ResultCode.SHARE_EXPIRED
        }

        test("getViewableMedia - 링크 소유자의 UPLOADED media 를 돌려준다") {
            // Given
            val found: Media = media()
            every { mediaRepository.getActiveMediaByStorageKey(ownerId = 1L, storageKey = STORAGE_KEY) } returns found

            // When
            val result: Media = shareService.getViewableMedia(link(expiresAt = now.plusDays(1)))

            // Then
            result shouldBeSameInstanceAs found
        }

        test("getSharableMedia - 본인 소유 UPLOADED media 가 없으면 NOT_FOUND") {
            // Given
            every { mediaRepository.getActiveMediaByStorageKey(ownerId = 1L, storageKey = STORAGE_KEY) } returns null

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.getSharableMedia(ShareCommand.IssueShareLink(userId = 1L, storageKey = STORAGE_KEY))
            }

            // Then
            ex.resultCode shouldBe ResultCode.NOT_FOUND
        }

        test("getSharableMedia - 인생네컷(PHOTO_BOOTH)이 아닌 media 는 NOT_FOUND") {
            // Given
            every { mediaRepository.getActiveMediaByStorageKey(ownerId = 1L, storageKey = STORAGE_KEY) } returns
                media(MediaType.USER_PROFILE)

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.getSharableMedia(ShareCommand.IssueShareLink(userId = 1L, storageKey = STORAGE_KEY))
            }

            // Then
            ex.resultCode shouldBe ResultCode.NOT_FOUND
        }

        test("getSharableMedia - 본인 소유 UPLOADED 인생네컷이면 돌려준다") {
            // Given
            val found: Media = media()
            every { mediaRepository.getActiveMediaByStorageKey(ownerId = 1L, storageKey = STORAGE_KEY) } returns found

            // When
            val result: Media = shareService.getSharableMedia(
                ShareCommand.IssueShareLink(userId = 1L, storageKey = STORAGE_KEY),
            )

            // Then
            result shouldBeSameInstanceAs found
        }

        test("createLink - 생성기 토큰과 (now + expiration) 을 초 단위로 자른 만료로 저장한다") {
            // Given
            val saved = slot<ShareLink>()
            every { tokenGenerator.generate() } returns validToken
            every { shareLinkRepository.save(capture(saved)) } answers { saved.captured }
            val nowWithNanos: LocalDateTime = now.withNano(123_456_789)

            // When
            val result: ShareLink = shareService.createLink(
                ShareCommand.IssueShareLink(userId = 1L, storageKey = STORAGE_KEY),
                nowWithNanos,
                Duration.ofDays(7),
            )

            // Then
            result.token shouldBe validToken
            result.userId shouldBe 1L
            result.storageKey shouldBe STORAGE_KEY
            result.expiresAt shouldBe now.plusDays(7)
        }

        test("findReusableLink - userId, storageKey, now 로 살아있는 링크를 찾는다") {
            // Given
            val alive: ShareLink = link(expiresAt = now.plusDays(1))
            every { shareLinkRepository.getLatestAlive(1L, STORAGE_KEY, now) } returns alive

            // When
            val result: ShareLink? = shareService.findReusableLink(ShareCommand.IssueShareLink(1L, STORAGE_KEY), now)

            // Then
            result shouldBeSameInstanceAs alive
        }

        test("renewLink - 같은 토큰을 유지하고 만료를 (now + expiration) 초 단위로 다시 잡아 저장한다") {
            // Given
            val alive: ShareLink = link(expiresAt = now.plusDays(1))
            every { shareLinkRepository.save(alive) } returns alive
            val nowWithNanos: LocalDateTime = now.withNano(123_456_789)

            // When
            val result: ShareLink = shareService.renewLink(alive, nowWithNanos, Duration.ofDays(7))

            // Then
            result.token shouldBe validToken
            result.expiresAt shouldBe now.plusDays(7)
            verify(exactly = 1) { shareLinkRepository.save(alive) }
        }

        test("requireActiveOwner - 공유한 사용자가 탈퇴했으면 SHARE_EXPIRED") {
            val ex: BusinessException = shouldThrow<BusinessException> { shareService.requireActiveOwner(false) }

            ex.resultCode shouldBe ResultCode.SHARE_EXPIRED
        }

        test("requireActiveOwner - 활성 사용자면 통과한다") {
            shareService.requireActiveOwner(true)
        }

        test("getSavableMedia - 공유자 UPLOADED media 가 없으면 SHARE_EXPIRED") {
            // Given
            every { mediaRepository.getActiveMediaByStorageKey(ownerId = 1L, storageKey = STORAGE_KEY) } returns null

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.getSavableMedia(link(expiresAt = now.plusDays(1)))
            }

            // Then
            ex.resultCode shouldBe ResultCode.SHARE_EXPIRED
        }

        test("getSavableMedia - 인생네컷(PHOTO_BOOTH)이 아니면 SHARE_EXPIRED") {
            // Given
            every { mediaRepository.getActiveMediaByStorageKey(ownerId = 1L, storageKey = STORAGE_KEY) } returns
                media(MediaType.ATTACHMENT)

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.getSavableMedia(link(expiresAt = now.plusDays(1)))
            }

            // Then
            ex.resultCode shouldBe ResultCode.SHARE_EXPIRED
        }

        test("getSavableMedia - 공유자 UPLOADED 인생네컷이면 돌려준다") {
            // Given
            val found: Media = media()
            every { mediaRepository.getActiveMediaByStorageKey(ownerId = 1L, storageKey = STORAGE_KEY) } returns found

            // When
            val result: Media = shareService.getSavableMedia(link(expiresAt = now.plusDays(1)))

            // Then
            result shouldBeSameInstanceAs found
        }

        val receiverId = 9L
        val copyCommand = ShareCommand.CopySharedMedia(userId = receiverId, token = validToken)

        fun receiverMedia(status: MediaStatus): Media = Media(
            id = 30L,
            storageKey = STORAGE_KEY,
            ownerId = receiverId,
            mediaType = MediaType.PHOTO_BOOTH,
            status = status,
            contentType = "image/jpeg",
        )

        test("sharedCopy - 원본의 key·타입·메타데이터를 받은 사람 소유 UPLOADED 비관리자 행으로 복사한다") {
            // Given
            val source = Media(
                id = 2L,
                storageKey = STORAGE_KEY,
                ownerId = 1L,
                mediaType = MediaType.PHOTO_BOOTH,
                status = MediaStatus.UPLOADED,
                contentType = "image/png",
                width = 1080,
                height = 1440,
                size = 1234L,
                adminManaged = true,
            )

            // When
            val copy: Media = Media.sharedCopy(source, receiverId)

            // Then
            copy.id shouldBe null
            copy.storageKey shouldBe STORAGE_KEY
            copy.ownerId shouldBe receiverId
            copy.mediaType shouldBe MediaType.PHOTO_BOOTH
            copy.status shouldBe MediaStatus.UPLOADED
            copy.contentType shouldBe "image/png"
            copy.width shouldBe 1080
            copy.height shouldBe 1440
            copy.size shouldBe 1234L
            copy.adminManaged shouldBe false
        }

        test("copyForReceiver - 받은 사람의 UPLOADED 행이 있으면 insert 없이 재사용한다") {
            // Given
            val uploaded: Media = receiverMedia(MediaStatus.UPLOADED)
            every { mediaRepository.getActiveMediaByStorageKey(receiverId, STORAGE_KEY) } returns uploaded

            // When
            val result: Media = shareService.copyForReceiver(copyCommand, media())

            // Then
            result shouldBeSameInstanceAs uploaded
            verify(exactly = 0) { mediaRepository.save(any()) }
            verify(exactly = 0) { mediaRepository.insert(any()) }
        }

        test("copyForReceiver - UPLOADED 행이 없으면(같은 key 의 INITIATED 행만 있어도) 원본 복사본을 UPLOADED 로 insert 한다") {
            // Given
            val inserted = slot<Media>()
            every { mediaRepository.getActiveMediaByStorageKey(receiverId, STORAGE_KEY) } returns null
            every { mediaRepository.insert(capture(inserted)) } answers { inserted.captured }

            // When
            val result: Media = shareService.copyForReceiver(copyCommand, media())

            // Then
            result.ownerId shouldBe receiverId
            result.storageKey shouldBe STORAGE_KEY
            result.status shouldBe MediaStatus.UPLOADED
            verify(exactly = 1) { mediaRepository.insert(any()) }
            verify(exactly = 0) { mediaRepository.save(any()) }
        }

        test("copyForReceiver - insert 가 ALREADY_REQUEST 면 재조회한 행을 돌려준다 (동시 요청)") {
            // Given
            val winner: Media = receiverMedia(MediaStatus.UPLOADED)
            every { mediaRepository.getActiveMediaByStorageKey(receiverId, STORAGE_KEY) } returnsMany
                listOf(null, winner)
            every { mediaRepository.insert(any()) } throws BusinessException(ResultCode.ALREADY_REQUEST)

            // When
            val result: Media = shareService.copyForReceiver(copyCommand, media())

            // Then
            result shouldBeSameInstanceAs winner
            verify(exactly = 2) { mediaRepository.getActiveMediaByStorageKey(receiverId, STORAGE_KEY) }
        }

        test("copyForReceiver - ALREADY_REQUEST 후 재조회도 없으면 그 예외를 다시 던진다") {
            // Given
            every { mediaRepository.getActiveMediaByStorageKey(receiverId, STORAGE_KEY) } returns null
            every { mediaRepository.insert(any()) } throws BusinessException(ResultCode.ALREADY_REQUEST)

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.copyForReceiver(copyCommand, media())
            }

            // Then
            ex.resultCode shouldBe ResultCode.ALREADY_REQUEST
            verify(exactly = 2) { mediaRepository.getActiveMediaByStorageKey(receiverId, STORAGE_KEY) }
        }

        test("copyForReceiver - ALREADY_REQUEST 가 아닌 예외는 재조회 없이 전파한다") {
            // Given
            every { mediaRepository.getActiveMediaByStorageKey(receiverId, STORAGE_KEY) } returns null
            every { mediaRepository.insert(any()) } throws BusinessException(ResultCode.ERROR)

            // When
            val ex: BusinessException = shouldThrow<BusinessException> {
                shareService.copyForReceiver(copyCommand, media())
            }

            // Then
            ex.resultCode shouldBe ResultCode.ERROR
            verify(exactly = 1) { mediaRepository.getActiveMediaByStorageKey(receiverId, STORAGE_KEY) }
        }
    })
