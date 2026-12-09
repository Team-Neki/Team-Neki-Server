package com.neki.api.media.application

import com.neki.api.media.application.dto.ShareResult
import com.neki.core.annotation.UseCase
import com.neki.domain.media.client.UserClient
import com.neki.domain.media.dto.ShareCommand
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.ShareLink
import com.neki.domain.media.service.ShareService
import java.time.LocalDateTime

/**
 * fileName       : CopySharedMediaUseCase
 * author         : darren
 * date           : 2026. 12. 5.
 * description    : 공유 링크로 받은 사진을 받은 사람 소유 media 로 확보한다 (S3 재업로드 없이 같은 storage_key 를 가리킨다).
 * - 검증 순서는 ViewSharedImageUseCase 와 같다: 토큰(404/410) → 공유자 탈퇴(410) → 공유자 media(410) + PHOTO_BOOTH(410).
 * - 트랜잭션을 걸지 않는다. ShareService.copyForReceiver 의 위반 후 재조회가 각 repository 호출의 자체 트랜잭션을 전제로 한다.
 *   open-in-view 가 꺼져 있어 실패한 save 의 EntityManager 는 rollback 과 함께 닫히고, 재조회는 새 EntityManager 로 한다.
 */
@UseCase
class CopySharedMediaUseCase(private val shareService: ShareService, private val userClient: UserClient) {

    fun execute(command: ShareCommand.CopySharedMedia): ShareResult.CopySharedMedia {
        val link: ShareLink = shareService.getViewableLink(command.token, LocalDateTime.now())

        shareService.requireActiveOwner(userClient.isActiveUser(link.userId))

        val source: Media = shareService.getSavableMedia(link)

        val media: Media = shareService.copyForReceiver(command, source)

        return ShareResult.CopySharedMedia(mediaId = media.id!!)
    }
}
