package com.neki.api.share.application

import com.neki.api.share.application.dto.ShareResult
import com.neki.api.share.config.ShareProperties
import com.neki.core.annotation.UseCase
import com.neki.domain.share.client.PhotoClient
import com.neki.domain.share.client.UserClient
import com.neki.domain.share.dto.ShareQuery
import com.neki.domain.share.external.SharedImageDelivery
import com.neki.domain.share.models.ShareLink
import com.neki.domain.share.models.SharePhoto
import com.neki.domain.share.models.SharedImageContent
import com.neki.domain.share.service.ShareService
import java.time.Duration
import java.time.LocalDateTime

/**
 * fileName       : ViewSharedImageUseCase
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : 공유 링크로 이미지 조회 (공개)
 * - 공유 시점의 소유자(link.userId)가 탈퇴했으면 410 으로 거른다.
 * - 같은 소유자로 사진을 다시 확인해 사진 soft delete, media 비 UPLOADED 를 410 으로 거른다.
 * - HEAD 는 같은 검증과 헤더만 만들고 이미지를 읽지 않는다. 공유 웹이 페이지를 열 때마다 HEAD 를 먼저 보낸다.
 */
@UseCase
class ViewSharedImageUseCase(
    private val shareService: ShareService,
    private val photoClient: PhotoClient,
    private val userClient: UserClient,
    private val sharedImageDelivery: SharedImageDelivery,
    private val shareProperties: ShareProperties,
) {

    fun execute(query: ShareQuery.ViewSharedImage): ShareResult.ViewSharedImage {
        val viewable: Viewable = verify(query.token)

        val content: SharedImageContent = sharedImageDelivery.deliver(viewable.photo, viewable.maxAge)

        return ShareResult.ViewSharedImage(content = content, maxAge = viewable.maxAge, expiresAt = viewable.expiresAt)
    }

    fun execute(query: ShareQuery.HeadSharedImage): ShareResult.HeadSharedImage {
        val viewable: Viewable = verify(query.token)

        return ShareResult.HeadSharedImage(maxAge = viewable.maxAge, expiresAt = viewable.expiresAt)
    }

    private fun verify(token: String): Viewable {
        val now: LocalDateTime = LocalDateTime.now()

        val link: ShareLink = shareService.getViewableLink(token, now)

        shareService.requireActiveOwner(userClient.isActiveUser(link.userId))

        val photo: SharePhoto =
            shareService.requireViewablePhoto(photoClient.findSharablePhoto(link.userId, link.photoId))

        val maxAge: Duration = minOf(link.remaining(now), shareProperties.cacheMaxAge)

        return Viewable(photo = photo, maxAge = maxAge, expiresAt = link.expiresAt)
    }

    private data class Viewable(val photo: SharePhoto, val maxAge: Duration, val expiresAt: LocalDateTime)
}
