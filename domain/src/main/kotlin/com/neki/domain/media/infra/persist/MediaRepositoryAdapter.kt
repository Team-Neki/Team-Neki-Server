package com.neki.domain.media.infra.persist

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.infra.persist.jpa.JpaMediaRepository
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.repository.MediaRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Repository

/**
 * fileName       : MediaRepositoryAdapter
 * author         : koo
 * date           : 2026. 1. 2. 오후 8:07
 * description    : Media Repository Adapter
 */
@Repository
class MediaRepositoryAdapter(private val jpaRepository: JpaMediaRepository) : MediaRepository {
    private val log: Logger = LoggerFactory.getLogger(javaClass)

    override fun getActiveMedia(id: Long): Media? = jpaRepository.findByIdAndStatus(id, MediaStatus.UPLOADED)

    override fun getActiveMedia(ownerId: Long, id: Long): Media? =
        jpaRepository.findByOwnerIdAndIdAndStatus(ownerId, id, MediaStatus.UPLOADED)

    override fun getActiveMediaByStorageKey(ownerId: Long, storageKey: String): Media? =
        jpaRepository.findByOwnerIdAndStorageKeyAndStatus(ownerId, storageKey, MediaStatus.UPLOADED)

    override fun getActiveMedias(ids: List<Long>): List<Media> =
        jpaRepository.findAllByIdInAndStatus(ids, MediaStatus.UPLOADED)

    override fun getActiveMedias(ownerId: Long, ids: List<Long>): List<Media> =
        jpaRepository.findAllByOwnerIdAndIdInAndStatus(ownerId, ids, MediaStatus.UPLOADED)

    override fun getMediaForUploadConfirmation(ownerId: Long, ids: List<Long>): List<Media> =
        jpaRepository.findAllByOwnerIdAndIdInAndStatusIn(
            ownerId,
            ids,
            listOf(MediaStatus.INITIATED, MediaStatus.UPLOADED),
        )

    override fun getMediaForUploadConfirmation(ids: List<Long>): List<Media> =
        jpaRepository.findAllByIdInAndStatusIn(ids, listOf(MediaStatus.INITIATED, MediaStatus.UPLOADED))

    override fun getMediasByStorageKeys(storageKeys: List<String>): List<Media> =
        jpaRepository.findAllByStorageKeyIn(storageKeys)

    override fun save(media: Media): Media = jpaRepository.save(media)

    override fun insert(media: Media): Media = try {
        jpaRepository.save(media)
    } catch (e: DataIntegrityViolationException) {
        log.warn(
            "[MediaInsertConflict] ownerId={} storageKey={} cause={}",
            media.ownerId,
            media.storageKey,
            e.mostSpecificCause.message,
        )
        throw BusinessException(ResultCode.ALREADY_REQUEST)
    }

    override fun saveAll(medias: List<Media>): List<Media> = jpaRepository.saveAll(medias)

    override fun delete(id: Long) {
        jpaRepository.deleteById(id)
    }

    override fun deleteAll(ids: List<Long>) {
        jpaRepository.deleteAllByIdInBatch(ids)
    }
}
