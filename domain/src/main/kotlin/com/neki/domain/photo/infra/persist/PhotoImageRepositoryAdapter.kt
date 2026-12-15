package com.neki.domain.photo.infra.persist

import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.SortOrder
import com.neki.core.exception.BusinessException
import com.neki.domain.photo.infra.persist.jpa.JpaPhotoImageRepository
import com.neki.domain.photo.infra.persist.jpa.PhotoImageQueryRepository
import com.neki.domain.photo.models.PhotoImage
import com.neki.domain.photo.models.PhotoWithFavorite
import com.neki.domain.photo.repository.PhotoImageFolderRepository
import com.neki.domain.photo.repository.PhotoImageRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Repository
import java.time.LocalDateTime

/**
 * fileName       : PhotoImageRepositoryAdapter
 * author         : koo
 * date           : 2026. 1. 2. 오후 8:25
 * description    : Photo image Repository Adapter
 */
@Repository
class PhotoImageRepositoryAdapter(
    private val jpaRepository: JpaPhotoImageRepository,
    private val queryRepository: PhotoImageQueryRepository,
    private val photoImageFolderRepository: PhotoImageFolderRepository,
) : PhotoImageRepository {

    override fun getOwnedPhotoWithFavorite(userId: Long, photoId: Long): PhotoWithFavorite? =
        queryRepository.findOwnedPhotoWithFavorite(userId, photoId)

    override fun save(photoImage: PhotoImage): PhotoImage = jpaRepository.save(photoImage)
    override fun saveAll(photoImages: List<PhotoImage>): List<PhotoImage> = try {
        jpaRepository.saveAll(photoImages)
    } catch (e: DataIntegrityViolationException) {
        throw BusinessException(ResultCode.ALREADY_REQUEST)
    }

    override fun getRegisteredMediaIds(mediaIds: List<Long>): Set<Long> =
        queryRepository.getRegisteredMediaIds(mediaIds)

    override fun listOwnedPhotos(userId: Long, offset: Int, limit: Int, sortOrder: SortOrder): List<PhotoImage> =
        queryRepository.findOwnedPhotos(userId, offset, limit, sortOrder)

    override fun listOwnedPhotosWithFavorite(
        userId: Long,
        folderId: Long?,
        offset: Int,
        limit: Int,
        sortOrder: SortOrder,
    ): List<PhotoWithFavorite> = queryRepository.findOwnedPhotosWithFavorite(userId, folderId, offset, limit, sortOrder)

    override fun listOwnedFavoritePhotos(
        userId: Long,
        offset: Int,
        limit: Int,
        sortOrder: SortOrder,
    ): List<PhotoImage> = queryRepository.findOwnedFavoritePhotos(userId, offset, limit, sortOrder)

    override fun deleteOwnedPhotos(userId: Long, photoIds: List<Long>): List<PhotoImage> {
        val photos = jpaRepository.findAllByUserIdAndIdIn(userId, photoIds)

        if (photos.isEmpty()) {
            return emptyList()
        }

        photos.forEach { it.softDelete() }
        jpaRepository.saveAll(photos)
        jpaRepository.flush()

        // 중간 테이블에서 연관 삭제
        photoImageFolderRepository.deleteByPhotoImageIds(photoIds)

        return photos
    }

    override fun getOwnedPhoto(userId: Long, photoId: Long): PhotoImage? =
        jpaRepository.findByUserIdAndId(userId, photoId)

    override fun getOwnedPhotos(userId: Long, photoIds: List<Long>): List<PhotoImage> =
        jpaRepository.findAllByUserIdAndIdIn(userId, photoIds)

    override fun existsOwnedPhoto(userId: Long, photoId: Long): Boolean =
        jpaRepository.existsByUserIdAndId(userId, photoId)

    // @SQLRestriction 으로 soft delete 된 사진은 제외된다
    override fun existsOwnedPhotoByMediaId(userId: Long, mediaId: Long): Boolean =
        jpaRepository.existsByUserIdAndMediaId(userId, mediaId)

    override fun getLatestFavoritePhoto(userId: Long): PhotoImage? = queryRepository.findLatestFavoritePhoto(userId)

    override fun countOwnedPhotos(userId: Long, folderId: Long?): Long =
        queryRepository.countOwnedPhotos(userId, folderId)

    override fun countOwnedFavoritePhotos(userId: Long): Long = queryRepository.countOwnedFavoritePhotos(userId)

    override fun findUserIdsUploadedBetween(
        userIds: Collection<Long>,
        start: LocalDateTime,
        endExclusive: LocalDateTime,
    ): Set<Long> = queryRepository.findUserIdsUploadedBetween(userIds, start, endExclusive)

    override fun findLastUploadedAtIfUploadedBetween(
        userIds: Collection<Long>,
        start: LocalDateTime,
        endExclusive: LocalDateTime,
    ): Map<Long, LocalDateTime> = queryRepository.findLastUploadedAtIfUploadedBetween(userIds, start, endExclusive)
}
