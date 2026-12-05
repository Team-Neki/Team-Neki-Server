package com.neki.domain.media.service

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.dto.ShareCommand
import com.neki.domain.media.external.ShareTokenGenerator
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.ShareLink
import com.neki.domain.media.models.ShareTokenPolicy
import com.neki.domain.media.repository.MediaRepository
import com.neki.domain.media.repository.ShareLinkRepository
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDateTime

/**
 * fileName       : ShareService
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : 사진(media) 공유 링크 도메인 서비스. 발급·재사용(만료 연장), 공개 조회 판정(404/410), 받은 사람 앨범 저장용 media 복제를 맡는다.
 * - 공유할 수 있는 media 는 본인 소유의 UPLOADED 인생네컷(PHOTO_BOOTH) 뿐이다. 그 외는 발급 시 NOT_FOUND.
 *
 * | 상황                              | 결과              |
 * |-----------------------------------|-------------------|
 * | 토큰 형식 오류                    | SHARE_NOT_FOUND   |
 * | DB 에 없음                        | SHARE_NOT_FOUND   |
 * | 만료                              | SHARE_EXPIRED     |
 * | 사진 삭제(media DELETED) / 비 UPLOADED | SHARE_EXPIRED |
 * | 공유한 사용자 탈퇴                | SHARE_EXPIRED     |
 * | 저장(POST /api/photos/shared): 조회와 같은 판정 + 비 PHOTO_BOOTH | SHARE_EXPIRED |
 */
@Component
class ShareService(
    private val shareLinkRepository: ShareLinkRepository,
    private val mediaRepository: MediaRepository,
    private val tokenGenerator: ShareTokenGenerator,
) {

    /** 본인 소유 UPLOADED 인생네컷이 아니면(없음, 타인 소유, 삭제, 다른 media 타입) NOT_FOUND */
    fun getSharableMedia(command: ShareCommand.IssueShareLink): Media =
        mediaRepository.getActiveMediaByStorageKey(ownerId = command.userId, storageKey = command.storageKey)
            ?.takeIf { it.mediaType == MediaType.PHOTO_BOOTH }
            ?: throw BusinessException(ResultCode.NOT_FOUND)

    fun findReusableLink(command: ShareCommand.IssueShareLink, now: LocalDateTime): ShareLink? =
        shareLinkRepository.getLatestAlive(command.userId, command.storageKey, now)

    /** 재사용하는 링크의 만료를 (now + expiration) 으로 다시 잡아 저장한다 */
    fun renewLink(link: ShareLink, now: LocalDateTime, expiration: Duration): ShareLink {
        link.renew(now, expiration)
        return shareLinkRepository.save(link)
    }

    fun createLink(command: ShareCommand.IssueShareLink, now: LocalDateTime, expiration: Duration): ShareLink =
        shareLinkRepository.save(
            ShareLink.issue(
                token = tokenGenerator.generate(),
                userId = command.userId,
                storageKey = command.storageKey,
                now = now,
                validFor = expiration,
            ),
        )

    /** 404: 형식 오류, 미존재 / 410: 존재하지만 만료 */
    fun getViewableLink(token: String, now: LocalDateTime): ShareLink {
        if (!ShareTokenPolicy.isWellFormed(token)) {
            throw BusinessException(ResultCode.SHARE_NOT_FOUND)
        }

        val link: ShareLink = shareLinkRepository.getByToken(token)
            ?: throw BusinessException(ResultCode.SHARE_NOT_FOUND)

        if (link.isExpired(now)) {
            throw BusinessException(ResultCode.SHARE_EXPIRED)
        }

        return link
    }

    /** 공유한 사용자가 탈퇴했으면 만료 전이라도 410 */
    fun requireActiveOwner(ownerActive: Boolean) {
        if (!ownerActive) {
            throw BusinessException(ResultCode.SHARE_EXPIRED)
        }
    }

    /** 링크는 유효하지만 사진이 지워졌거나(media DELETED) media 가 UPLOADED 가 아니면 410 */
    fun getViewableMedia(link: ShareLink): Media =
        mediaRepository.getActiveMediaByStorageKey(ownerId = link.userId, storageKey = link.storageKey)
            ?: throw BusinessException(ResultCode.SHARE_EXPIRED)

    /** 저장 가능한 원본: 공개 조회 기준(공유자 소유 UPLOADED) + PHOTO_BOOTH. 아니면 410 */
    fun getSavableMedia(link: ShareLink): Media =
        getViewableMedia(link).takeIf { it.mediaType == MediaType.PHOTO_BOOTH }
            ?: throw BusinessException(ResultCode.SHARE_EXPIRED)

    /**
     * 받은 사람 소유의 UPLOADED media 를 재사용하거나 새로 만든다 (멱등).
     * - 조회 범위는 V54 unique(status = 'UPLOADED')와 같다. 사본은 항상 UPLOADED 로 INSERT 한다.
     *   같은 key 의 비 UPLOADED 행(INITIATED 등)은 제약 범위 밖이라 그대로 두고 새 UPLOADED 행을 만든다.
     * - 공유자가 자기 링크를 저장하면 원본 행(UPLOADED)을 그대로 돌려주므로 새 행이 생기지 않는다.
     * - 동시 요청의 unique 위반은 재조회로 흡수한다.
     * - 반드시 트랜잭션 밖에서 호출할 것. 위반이 난 INSERT 가 바깥 트랜잭션을 aborted 상태로 만들어 재조회가 실패한다.
     */
    fun copyForReceiver(command: ShareCommand.CopySharedMedia, source: Media): Media {
        val uploaded: Media? = mediaRepository.getActiveMediaByStorageKey(command.userId, source.storageKey)
        if (uploaded != null) return uploaded

        return try {
            mediaRepository.insert(Media.sharedCopy(source, command.userId))
        } catch (e: BusinessException) {
            if (e.resultCode != ResultCode.ALREADY_REQUEST) throw e
            mediaRepository.getActiveMediaByStorageKey(command.userId, source.storageKey) ?: throw e
        }
    }
}
