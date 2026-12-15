package com.neki.domain.photo.repository

import com.neki.core.domain.vo.SortOrder
import com.neki.domain.photo.models.PhotoImage
import com.neki.domain.photo.models.PhotoWithFavorite
import java.time.LocalDateTime

/**
 * fileName       : PhotoImageRepository
 * author         : koo
 * date           : 2026. 1. 2. 오후 8:26
 * description    : Photo image repository port
 */
interface PhotoImageRepository {

    /**
     * 저장
     */
    fun save(photoImage: PhotoImage): PhotoImage

    fun saveAll(photoImages: List<PhotoImage>): List<PhotoImage>

    fun getRegisteredMediaIds(mediaIds: List<Long>): Set<Long>

    /**
     * 조회
     */
    fun existsOwnedPhoto(userId: Long, photoId: Long): Boolean

    /** 삭제되지 않은 내 사진 중 이 media 를 가리키는 사진이 있는지 */
    fun existsOwnedPhotoByMediaId(userId: Long, mediaId: Long): Boolean

    fun getOwnedPhoto(userId: Long, photoId: Long): PhotoImage?

    fun getOwnedPhotos(userId: Long, photoIds: List<Long>): List<PhotoImage>

    fun getLatestFavoritePhoto(userId: Long): PhotoImage?

    fun getOwnedPhotoWithFavorite(userId: Long, photoId: Long): PhotoWithFavorite?

    fun listOwnedPhotos(userId: Long, offset: Int, limit: Int, sortOrder: SortOrder): List<PhotoImage>

    fun listOwnedPhotosWithFavorite(
        userId: Long,
        folderId: Long?,
        offset: Int,
        limit: Int,
        sortOrder: SortOrder,
    ): List<PhotoWithFavorite>

    fun listOwnedFavoritePhotos(userId: Long, offset: Int, limit: Int, sortOrder: SortOrder): List<PhotoImage>

    fun countOwnedPhotos(userId: Long, folderId: Long?): Long

    fun countOwnedFavoritePhotos(userId: Long): Long

    /**
     * userIds 중 [start, endExclusive) 에 올린 사진이 있는 user_id. 삭제된 사진은 제외한다.
     * userIds 는 IN 바인드 파라미터가 되므로 호출부 페이지 크기가 PostgreSQL 파라미터 한도(32767) 를 넘지 않게 한다.
     */
    fun findUserIdsUploadedBetween(
        userIds: Collection<Long>,
        start: LocalDateTime,
        endExclusive: LocalDateTime,
    ): Set<Long>

    /**
     * userIds 중 [start, endExclusive) 에 올린 사진이 있는 유저마다 마지막 업로드 시각. 삭제된 사진은 제외한다.
     * 마지막 업로드에는 상한이 없다(endExclusive 이후 업로드도 반영). 그 구간에 올리지 않은 유저는 키가 없다.
     * userIds 는 IN 바인드 파라미터가 되므로 호출부 페이지 크기가 PostgreSQL 파라미터 한도(32767) 를 넘지 않게 한다.
     */
    fun findLastUploadedAtIfUploadedBetween(
        userIds: Collection<Long>,
        start: LocalDateTime,
        endExclusive: LocalDateTime,
    ): Map<Long, LocalDateTime>

    /**
     * 삭제
     */
    fun deleteOwnedPhotos(userId: Long, photoIds: List<Long>): List<PhotoImage>
}
