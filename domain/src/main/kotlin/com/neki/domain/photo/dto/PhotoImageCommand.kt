package com.neki.domain.photo.dto

import com.neki.domain.photo.models.UploadMethod
import java.time.LocalDateTime

/**
 * fileName       : PhotoImageCommand
 * author         : koo
 * date           : 2026. 7. 21.
 * description    : Photo image domain command
 */
object PhotoImageCommand {
    /** 사진을 만들면서 담을 폴더(선택)를 지정하는 command */
    interface FolderTargeted : UserScoped {
        val folderId: Long?
    }

    data class UploadPhoto(
        override val userId: Long,
        override val folderId: Long?,
        val uploads: List<Item>,
        val favorite: Boolean,
    ) : FolderTargeted {
        data class Item(
            val mediaId: Long,
            val uploadMethod: UploadMethod?,
            val memo: String?,
            val capturedAt: LocalDateTime?,
        )
    }

    /** 공유 링크(token)로 받은 사진을 내 앨범에 저장한다 */
    data class SaveSharedPhoto(override val userId: Long, val token: String, override val folderId: Long?) :
        FolderTargeted

    data class DeletePhotos(override val userId: Long, val photoIds: List<Long>) : UserScoped

    @Deprecated(message = "PUT API 변경 후 제거")
    data class UpdatePhoto(override val userId: Long, val photoId: Long, val memo: String?) : UserScoped

    data class PutPhoto(
        override val userId: Long,
        val photoId: Long,
        val memo: String?,
        val capturedAt: LocalDateTime?,
    ) : UserScoped

    data class UpdatePhotoFavorite(override val userId: Long, val photoId: Long, val favorite: Boolean) : UserScoped
}
