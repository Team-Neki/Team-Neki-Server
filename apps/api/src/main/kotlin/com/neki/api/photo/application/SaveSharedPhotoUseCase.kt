package com.neki.api.photo.application

import com.neki.core.annotation.UseCase
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.photo.client.MediaClient
import com.neki.domain.photo.dto.PhotoImageCommand
import com.neki.domain.photo.models.PhotoImage
import com.neki.domain.photo.service.FolderService
import com.neki.domain.photo.service.PhotoService

/**
 * fileName       : SaveSharedPhotoUseCase
 * author         : darren
 * date           : 2026. 12. 5.
 * description    : 공유 링크로 받은 사진을 내 앨범에 저장한다 (S3 재업로드 없음, upload_method=SHARE).
 * - 폴더 검증을 부수효과(media 확보) 전에 해서, 폴더가 잘못되면 media 를 만들지 않는다.
 * - media 확보(mediaClient.copySharedMedia)는 트랜잭션 밖에서 호출한다. 동시 요청의 unique 위반 후 재조회가 자체 트랜잭션을 전제로 한다.
 * - 이미 저장된 사진이면 아무것도 바꾸지 않고 성공한다. folderId 가 와도 기존 사진의 폴더는 바꾸지 않는다.
 * - 사진 저장이 실패해도 media 를 보상 삭제하지 않는다. 동시 요청은 같은 media 를 공유하므로 지우면 먼저 저장된 사진이 깨진다.
 *   고아 media(UPLOADED)는 화면에 보이지 않고 다음 요청이 재사용한다.
 * - 토큰은 로그에 남기지 않는다.
 */
@UseCase
class SaveSharedPhotoUseCase(
    private val photoService: PhotoService,
    private val folderService: FolderService,
    private val mediaClient: MediaClient,
    private val transactionRunner: TransactionRunner,
) {

    fun execute(command: PhotoImageCommand.SaveSharedPhoto) {
        folderService.validateFolderOwnership(command)

        val mediaId: Long = mediaClient.copySharedMedia(command.userId, command.token)

        if (photoService.existsOwnedPhotoOfMedia(command, mediaId)) return

        try {
            transactionRunner.run {
                val photo: PhotoImage = photoService.createSharedPhoto(command, mediaId)
                val photoIds: List<Long> = photoService.savePhotos(listOf(photo)).map { it.id!! }
                folderService.addPhotosToFolder(command, photoIds)
            }
        } catch (e: BusinessException) {
            // 동시 요청이 먼저 저장했다
            if (e.resultCode == ResultCode.ALREADY_REQUEST) return
            throw e
        }
    }
}
