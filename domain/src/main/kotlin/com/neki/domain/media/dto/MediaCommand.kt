package com.neki.domain.media.dto

import com.neki.domain.media.models.MediaType

/**
 * fileName       : MediaCommand
 * author         : koo
 * date           : 2026. 7. 21.
 * description    : Media domain command
 */
object MediaCommand {
    data class ConfirmMediasUploaded(val ownerId: Long, val mediaIds: List<Long>)

    data class GenerateUploadTicket(val ownerId: Long, val items: List<Item>, val adminManaged: Boolean = false) {
        data class Item(
            val filename: String?,
            val contentType: String,
            val mediaType: MediaType,
            val width: Int? = null,
            val height: Int? = null,
            val size: Long? = null,
        )
    }

    data class GenerateQrDumpUploadTicket(val ownerId: Long)

    data class DeleteMedias(val ownerId: Long, val mediaIds: List<Long>)

    // 관리자 경로 업로드 확정. 소유자 대신 관리자 업로드 표시(adminManaged)와 미디어 타입으로 검사한다
    data class ConfirmAdminUploads(val mediaIds: List<Long>, val mediaType: MediaType)
}
