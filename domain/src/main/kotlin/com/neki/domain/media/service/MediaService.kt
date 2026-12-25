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
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.MediaUploadTicket
import com.neki.domain.media.models.MediaUploadTickets
import com.neki.domain.media.models.StoredObject
import com.neki.domain.media.models.UploadConfirmStatus
import com.neki.domain.media.repository.MediaRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * fileName       : MediaService
 * author         : koo
 * date           : 2026. 8. 3. 오전 12:56
 * description    : Media 도메인 서비스
 */
@Component
class MediaService(private val mediaRepository: MediaRepository, private val mediaStorage: MediaStorage) {
    private val log: Logger = LoggerFactory.getLogger(javaClass)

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
     * storageKey -> mediaId. 업로드 확정 전 미디어도 찾는다. 없는 storageKey 가 하나라도 있으면 UPLOAD_FAILED
     * (mediaId 로 받던 때 없는 id 가 업로드 확정에서 실패하던 것과 같은 결과).
     * 관리자 경로 전용이라 공유 저장 복사본(비 관리자 PHOTO_BOOTH)은 보지 않는다.
     */
    fun getMediaIds(query: MediaQuery.GetMediaIds): Map<String, Long> {
        // storage_key 하나에 여러 행이 생기는 것은 공유 저장 복사본(비 관리자 PHOTO_BOOTH)뿐이라 그 행들을 제외한다.
        // 관리자 표시가 없는 기존 로고(V43 이전 업로드)는 브랜드 수정에서 그대로 다시 보낼 수 있어 남긴다.
        // admin 키는 MediaKey 가 UUID 로 새로 만들고 복사 대상(PHOTO_BOOTH)이 아니라 남은 행끼리는 겹치지 않는다.
        val mediaIds: Map<String, Long> = mediaRepository.getMediasByStorageKeys(query.storageKeys.distinct())
            .filterNot { !it.adminManaged && it.mediaType == MediaType.PHOTO_BOOTH }
            .associate { it.storageKey to it.id!! }
        if (!mediaIds.keys.containsAll(query.storageKeys)) throw BusinessException(ResultCode.UPLOAD_FAILED)
        return mediaIds
    }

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
     * 관리자 경로 업로드 확정. 관리자 업로드 표시(adminManaged)·타입·상태가 맞지 않거나, 스토리지 객체가 없거나
     * [ADMIN_UPLOAD_MAX_BYTES] 를 넘거나, 실제 바이트 형식이 선언한 Content-Type 과 다르면 UPLOAD_FAILED.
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
            val stored: StoredObject? = mediaStorage.inspect(media.storageKey)
            val rejectReason: String? = when {
                stored == null -> "missing"
                stored.size > ADMIN_UPLOAD_MAX_BYTES -> "too_large"
                !stored.hasSignatureOf(media.contentType) -> "format_mismatch"
                else -> null
            }
            if (rejectReason != null) {
                log.warn(
                    "[AdminUploadRejected] reason={} mediaId={} storageKey={} contentType={} size={}",
                    rejectReason,
                    media.id,
                    media.storageKey,
                    media.contentType,
                    stored?.size,
                )
                // 등록된 적 없는 INITIATED 객체라 지워도 안전하다. 남겨 두면 이미지 프록시가 key 로 바로 읽을 수 있다
                if (stored != null) mediaStorage.deleteByKey(media.storageKey)
                throw BusinessException(ResultCode.UPLOAD_FAILED)
            }
            media.markAsUploaded()
            mediaRepository.save(media)
        }
    }

    fun rollbackToInitiated(command: MediaCommand.ConfirmMediasUploaded) {
        val medias: List<Media> = mediaRepository.getMediaForUploadConfirmation(command.ownerId, command.mediaIds)
        medias.forEach {
            it.markAsInitiated()
            mediaRepository.save(it)
        }
    }

    /**
     * 행 상태만 DELETED 로 바꾸며 S3 객체는 지우지 않는다 (같은 storage_key 를 다른 소유자 행이 쓸 수 있다).
     */
    fun deleteMedias(command: MediaCommand.DeleteMedias): List<Media> {
        val foundMedias: List<Media> = mediaRepository.getActiveMedias(command.ownerId, command.mediaIds)
        foundMedias.forEach { it.markAsDeleted() }
        return mediaRepository.saveAll(foundMedias)
    }

    companion object {
        // 운영 WebP 포즈는 최대 341KB(2026-11-30), 문제를 일으킨 원본 PNG·JPEG 는 1.6~5.7MB 다. 3배 여유를 두고 원본은 걸러지는 값
        const val ADMIN_UPLOAD_MAX_BYTES: Long = 1024L * 1024
    }
}
