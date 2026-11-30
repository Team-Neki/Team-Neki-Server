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
 * description    : 사진(media) 공유 링크 도메인 서비스. 발급·재사용(만료 연장)과 공개 조회 판정(404/410)을 맡는다.
 * - 공유할 수 있는 media 는 본인 소유의 UPLOADED 인생네컷(PHOTO_BOOTH) 뿐이다. 그 외는 발급 시 NOT_FOUND.
 *
 * | 상황                              | 결과              |
 * |-----------------------------------|-------------------|
 * | 토큰 형식 오류                    | SHARE_NOT_FOUND   |
 * | DB 에 없음 (soft-deleted 링크 포함) | SHARE_NOT_FOUND   |
 * | 만료                              | SHARE_EXPIRED     |
 * | 사진 삭제(media DELETED) / 비 UPLOADED | SHARE_EXPIRED |
 * | 공유한 사용자 탈퇴                | SHARE_EXPIRED     |
 *
 * soft-deleted 링크는 @SQLRestriction 때문에 조회되지 않아 404 가 된다. 링크를 soft delete 하는
 * 코드 경로(공유 취소 API)가 아직 없어서 우회 쿼리를 두지 않았다. 취소 API 를 추가할 때 410 이 필요하면
 * 삭제 포함 조회를 추가하고 이 판정을 바꾼다.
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

    /** 404: 형식 오류, 미존재(soft-deleted 포함) / 410: 존재하지만 만료 */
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
}
