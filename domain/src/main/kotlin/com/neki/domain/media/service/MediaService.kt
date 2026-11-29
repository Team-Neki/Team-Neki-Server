package com.neki.domain.media.service

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.dto.MediaCommand
import com.neki.domain.media.dto.MediaQuery
import com.neki.domain.media.external.MediaStorage
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaKey
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.models.MediaStorageUploadTicket
import com.neki.domain.media.models.MediaUploadTicket
import com.neki.domain.media.models.MediaUploadTickets
import com.neki.domain.media.models.UploadConfirmStatus
import com.neki.domain.media.repository.MediaRepository
import org.springframework.stereotype.Component

/**
 * fileName       : MediaService
 * author         : koo
 * date           : 2026. 8. 3. 오전 12:56
 * description    : Media 도메인 서비스
 */
@Component
class MediaService(private val mediaRepository: MediaRepository, private val mediaStorage: MediaStorage) {

    fun getActiveMedia(query: MediaQuery.GetMediaMetadata): Media {
        val media: Media? = query.ownerId?.let {
            mediaRepository.getActiveMedia(it, query.mediaId)
        } ?: mediaRepository.getActiveMedia(query.mediaId)

        return media ?: throw BusinessException(ResultCode.NOT_FOUND)
    }

    fun getActiveMedias(query: MediaQuery.GetMediaMetadataList): List<Media> = query.ownerId?.let {
        mediaRepository.getActiveMedias(it, query.mediaIds)
    } ?: mediaRepository.getActiveMedias(query.mediaIds)

    fun getActiveMedias(query: MediaQuery.GetMedias): List<Media> =
        mediaRepository.getActiveMedias(query.ownerId, query.mediaIds)

    /**
     * 업로드가 확인된(UPLOADED) 미디어의 mediaId -> storageKey. 그 밖의 mediaId 는 결과에 없다.
     */
    fun getActiveStorageKeys(query: MediaQuery.GetMediaMetadataList): Map<Long, String> =
        if (query.mediaIds.isEmpty()) emptyMap() else getActiveMedias(query).associate { it.id!! to it.storageKey }

    fun issueUploadTickets(command: MediaCommand.GenerateUploadTicket): MediaUploadTickets {
        val tickets: List<MediaUploadTicket> = command.items.map { item ->
            val storageKey: String = item.filename
                ?.let { MediaKey.generate(item.mediaType, it, item.contentType) }
                ?: MediaKey.generateFromContentType(item.mediaType, item.contentType)

            val media = Media(
                storageKey = storageKey,
                ownerId = command.ownerId,
                mediaType = item.mediaType,
                contentType = item.contentType,
                width = item.width,
                height = item.height,
                size = item.size,
                adminManaged = command.adminManaged,
            )
            val savedMedia: Media = mediaRepository.save(media)

            val uploadTicket: MediaStorageUploadTicket = mediaStorage.generateUploadTicket(
                key = storageKey,
                contentType = item.contentType,
            )

            MediaUploadTicket(savedMedia, uploadTicket)
        }

        return MediaUploadTickets(tickets)
    }

    /**
     * QR 파싱 실패 HTML 덤프용 업로드 티켓. 확인 단계가 없는 디버그 덤프라 Media 행을 만들지 않는다.
     */
    fun issueQrDumpUploadTicket(command: MediaCommand.GenerateQrDumpUploadTicket): MediaStorageUploadTicket =
        mediaStorage.generateUploadTicket(
            key = MediaKey.generateQrDump(command.ownerId),
            contentType = MediaKey.QR_DUMP_CONTENT_TYPE,
        )

    fun getExistsMap(command: MediaCommand.ConfirmMediasUploaded): Map<Long, Boolean> {
        val medias: List<Media> = mediaRepository.getMediaForUploadConfirmation(command.ownerId, command.mediaIds)

        return medias
            .filter { !it.isUploaded() }
            .associate { it.id!! to mediaStorage.exists(it.storageKey) }
    }

    fun confirmMediasUploaded(
        command: MediaCommand.ConfirmMediasUploaded,
        storageExistsMap: Map<Long, Boolean>,
    ): Map<Long, UploadConfirmStatus> {
        val freshMedias: List<Media> = mediaRepository.getMediaForUploadConfirmation(
            command.ownerId,
            command.mediaIds,
        )

        val freshMediaMap: Map<Long, Media> = freshMedias.associateBy { it.id!! }

        return command.mediaIds.associateWith { mediaId ->
            val media: Media? = freshMediaMap[mediaId]
            if (media == null) {
                UploadConfirmStatus.NOT_FOUND
            } else {
                confirmUpload(media, storageExistsMap[mediaId] == true)
            }
        }
    }

    private fun confirmUpload(media: Media, storageExists: Boolean): UploadConfirmStatus {
        val wasUploaded: Boolean = media.isUploaded()

        val status: UploadConfirmStatus = media.confirmUpload(storageExists)

        if (!wasUploaded && status == UploadConfirmStatus.CONFIRMED) {
            mediaRepository.save(media)
        }

        return status
    }

    /**
     * 관리자 경로 업로드 확정. 관리자 업로드 표시(adminManaged)·타입·상태가 맞지 않거나 스토리지에 객체가 없으면 UPLOAD_FAILED.
     * 상태 전환은 호출자 트랜잭션의 dirty checking 으로 반영되므로 트랜잭션 안에서 부른다.
     */
    fun confirmAdminUploads(command: MediaCommand.ConfirmAdminUploads) {
        val medias: List<Media> = mediaRepository.getMediaForUploadConfirmation(command.mediaIds)
        if (medias.size != command.mediaIds.distinct().size ||
            medias.any {
                !it.adminManaged ||
                    it.mediaType != command.mediaType ||
                    it.status !in setOf(MediaStatus.INITIATED, MediaStatus.UPLOADED)
            }
        ) {
            throw BusinessException(ResultCode.UPLOAD_FAILED)
        }

        medias.filterNot { it.isUploaded() }.forEach { media ->
            if (!mediaStorage.exists(media.storageKey)) throw BusinessException(ResultCode.UPLOAD_FAILED)
            media.markAsUploaded()
        }
    }

    fun rollbackToInitiated(command: MediaCommand.ConfirmMediasUploaded) {
        val medias: List<Media> = mediaRepository.getMediaForUploadConfirmation(command.ownerId, command.mediaIds)
        medias.forEach {
            it.markAsInitiated()
            mediaRepository.save(it)
        }
    }

    fun deleteMedias(command: MediaCommand.DeleteMedias): List<Media> {
        val foundMedias: List<Media> = mediaRepository.getActiveMedias(command.ownerId, command.mediaIds)
        foundMedias.forEach { it.markAsDeleted() }
        return mediaRepository.saveAll(foundMedias)
    }
}
