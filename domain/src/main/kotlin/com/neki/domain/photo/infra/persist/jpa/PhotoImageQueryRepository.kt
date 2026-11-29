package com.neki.domain.photo.infra.persist.jpa

import com.neki.core.domain.vo.SortOrder
import com.neki.domain.photo.models.PhotoImage
import com.neki.domain.photo.models.PhotoWithFavorite
import com.neki.domain.photo.models.QFavoritePhoto.favoritePhoto
import com.neki.domain.photo.models.QPhotoImage.photoImage
import com.neki.domain.photo.models.QPhotoImageFolder.photoImageFolder
import com.querydsl.core.types.Projections
import com.querydsl.core.types.dsl.CaseBuilder
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository

/**
 * fileName       : PhotoImageQueryRepository
 * author         : koo
 * date           : 2026. 1. 13. 오후 10:40
 * description    : PhotoImage QueryDSL Repository for pagination
 */
@Repository
class PhotoImageQueryRepository(private val queryFactory: JPAQueryFactory) {

    fun findOwnedPhotos(userId: Long, offset: Int, limit: Int, sortOrder: SortOrder): List<PhotoImage> =
        queryFactory.selectFrom(photoImage)
            .where(
                photoImage.deletedAt.isNull,
                photoImage.userId.eq(userId),
            )
            .orderBy(
                when (sortOrder) {
                    SortOrder.ASC -> photoImage.createdAt.asc()
                    SortOrder.DESC -> photoImage.createdAt.desc()
                },
            )
            .offset(offset.toLong())
            .limit(limit.toLong())
            .fetch()

    fun findOwnedPhotosWithFavorite(
        userId: Long,
        folderId: Long?,
        offset: Int,
        limit: Int,
        sortOrder: SortOrder,
    ): List<PhotoWithFavorite> {
        val query = queryFactory
            .select(
                Projections.constructor(
                    PhotoWithFavorite::class.java,
                    photoImage,
                    CaseBuilder()
                        .`when`(favoritePhoto.id.photoId.isNotNull).then(true)
                        .otherwise(false),
                ),
            )
            .from(photoImage)
            .leftJoin(favoritePhoto)
            .on(
                favoritePhoto.id.userId.eq(photoImage.userId),
                favoritePhoto.id.photoId.eq(photoImage.id),
            )

        if (folderId != null) {
            query.innerJoin(photoImageFolder)
                .on(
                    photoImageFolder.photoImageId.eq(photoImage.id),
                    photoImageFolder.folderId.eq(folderId),
                )
        }

        return query
            .where(photoImage.deletedAt.isNull, photoImage.userId.eq(userId))
            .orderBy(
                when (sortOrder) {
                    SortOrder.ASC -> photoImage.createdAt.asc()
                    SortOrder.DESC -> photoImage.createdAt.desc()
                },
            )
            .offset(offset.toLong())
            .limit(limit.toLong())
            .fetch()
    }

    fun findOwnedFavoritePhotos(userId: Long, offset: Int, limit: Int, sortOrder: SortOrder): List<PhotoImage> =
        queryFactory.selectFrom(photoImage)
            .innerJoin(favoritePhoto)
            .on(
                favoritePhoto.id.userId.eq(photoImage.userId),
                favoritePhoto.id.photoId.eq(photoImage.id),
            )
            .where(
                photoImage.deletedAt.isNull,
                photoImage.userId.eq(userId),
            )
            .orderBy(
                when (sortOrder) {
                    SortOrder.ASC -> photoImage.createdAt.asc()
                    SortOrder.DESC -> photoImage.createdAt.desc()
                },
            )
            .offset(offset.toLong())
            .limit(limit.toLong())
            .fetch()

    fun findLatestFavoritePhoto(userId: Long): PhotoImage? = queryFactory.selectFrom(photoImage)
        .innerJoin(favoritePhoto)
        .on(
            favoritePhoto.id.userId.eq(photoImage.userId),
            favoritePhoto.id.photoId.eq(photoImage.id),
        )
        .where(
            photoImage.deletedAt.isNull,
            photoImage.userId.eq(userId),
        )
        .orderBy(favoritePhoto.createdAt.desc())
        .limit(1)
        .fetchOne()

    fun findOwnedPhotoWithFavorite(userId: Long, photoId: Long): PhotoWithFavorite? = queryFactory
        .select(
            Projections.constructor(
                PhotoWithFavorite::class.java,
                photoImage,
                CaseBuilder()
                    .`when`(favoritePhoto.id.photoId.isNotNull).then(true)
                    .otherwise(false),
            ),
        )
        .from(photoImage)
        .leftJoin(favoritePhoto)
        .on(
            favoritePhoto.id.userId.eq(photoImage.userId),
            favoritePhoto.id.photoId.eq(photoImage.id),
        )
        .where(
            photoImage.deletedAt.isNull,
            photoImage.userId.eq(userId),
            photoImage.id.eq(photoId),
        )
        .fetchOne()

    fun getPhotoIdsByFolderIds(userId: Long, folderIds: List<Long>): List<Long> {
        if (folderIds.isEmpty()) return emptyList()

        return queryFactory
            .select(photoImage.id)
            .from(photoImage)
            .innerJoin(photoImageFolder)
            .on(photoImageFolder.photoImageId.eq(photoImage.id))
            .where(
                photoImage.deletedAt.isNull,
                photoImage.userId.eq(userId),
                photoImageFolder.folderId.`in`(folderIds),
            )
            .fetch()
    }

    fun getRegisteredMediaIds(mediaIds: List<Long>): Set<Long> {
        if (mediaIds.isEmpty()) return emptySet()

        return queryFactory
            .select(photoImage.mediaId)
            .from(photoImage)
            .where(photoImage.deletedAt.isNull, photoImage.mediaId.`in`(mediaIds))
            .fetch()
            .toSet()
    }

    fun countOwnedPhotos(userId: Long, folderId: Long?): Long {
        val query = queryFactory
            .select(photoImage.count())
            .from(photoImage)

        if (folderId != null) {
            query.innerJoin(photoImageFolder)
                .on(
                    photoImageFolder.photoImageId.eq(photoImage.id),
                    photoImageFolder.folderId.eq(folderId),
                )
        }

        return query
            .where(photoImage.deletedAt.isNull, photoImage.userId.eq(userId))
            .fetchOne() ?: 0L
    }

    fun countOwnedFavoritePhotos(userId: Long): Long = queryFactory
        .select(photoImage.count())
        .from(photoImage)
        .innerJoin(favoritePhoto)
        .on(
            favoritePhoto.id.userId.eq(photoImage.userId),
            favoritePhoto.id.photoId.eq(photoImage.id),
        )
        .where(photoImage.deletedAt.isNull, photoImage.userId.eq(userId))
        .fetchOne() ?: 0L
}
