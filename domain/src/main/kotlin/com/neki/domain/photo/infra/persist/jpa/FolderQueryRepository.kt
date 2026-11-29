package com.neki.domain.photo.infra.persist.jpa

import com.neki.domain.photo.models.FolderStats
import com.neki.domain.photo.models.QFolder.folder
import com.neki.domain.photo.models.QPhotoImage
import com.neki.domain.photo.models.QPhotoImage.photoImage
import com.neki.domain.photo.models.QPhotoImageFolder
import com.neki.domain.photo.models.QPhotoImageFolder.photoImageFolder
import com.querydsl.jpa.JPAExpressions
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository

/**
 * fileName       : FolderQueryRepository
 * author         : koo
 * date           : 2026. 1. 16. 오후 10:48
 * description    : Folder Querydsl 구현체
 */
@Repository
class FolderQueryRepository(private val queryFactory: JPAQueryFactory) {

    fun deleteOwnedFolders(userId: Long, folderIds: List<Long>): Int {
        if (folderIds.isEmpty()) return 0

        return queryFactory
            .delete(folder)
            .where(folder.userId.eq(userId), folder.id.`in`(folderIds))
            .execute().toInt()
    }

    fun findOwnedFoldersWithStats(userId: Long, limit: Int?): List<FolderStats> {
        val latestPhotoDate = photoImage.createdAt.max()

        val folderStats = queryFactory
            .select(folder.id, folder.name, photoImage.id.count(), latestPhotoDate)
            .from(folder)
            .leftJoin(photoImageFolder).on(photoImageFolder.folderId.eq(folder.id))
            .leftJoin(photoImage).on(
                photoImage.id.eq(photoImageFolder.photoImageId),
                photoImage.deletedAt.isNull,
                photoImage.userId.eq(userId),
            )
            .where(folder.userId.eq(userId))
            .groupBy(folder.id, folder.name)
            .orderBy(latestPhotoDate.desc().nullsLast(), folder.createdAt.desc())
            .apply { limit?.let { limit(it.toLong()) } }
            .fetch()

        if (folderStats.isEmpty()) return emptyList()

        val folderIdsWithPhotos = folderStats
            .filter { it.get(photoImage.id.count())!! > 0L }
            .mapNotNull { it.get(folder.id) }

        val coverMap = if (folderIdsWithPhotos.isNotEmpty()) {
            val latestPhoto = QPhotoImage("latestPhoto")
            val maxIdSubquery = QPhotoImage("maxIdSubquery")
            val latestPhotoFolder = QPhotoImageFolder("latestPhotoFolder")
            val maxIdPhotoFolder = QPhotoImageFolder("maxIdPhotoFolder")

            queryFactory
                .select(latestPhotoFolder.folderId, latestPhoto.mediaId)
                .from(latestPhoto)
                .join(latestPhotoFolder).on(latestPhotoFolder.photoImageId.eq(latestPhoto.id))
                .where(
                    latestPhoto.userId.eq(userId),
                    latestPhoto.deletedAt.isNull,
                    latestPhotoFolder.folderId.`in`(folderIdsWithPhotos),
                    latestPhoto.id.eq(
                        JPAExpressions
                            .select(maxIdSubquery.id.max())
                            .from(maxIdSubquery)
                            .join(maxIdPhotoFolder).on(maxIdPhotoFolder.photoImageId.eq(maxIdSubquery.id))
                            .where(
                                maxIdPhotoFolder.folderId.eq(latestPhotoFolder.folderId),
                                maxIdSubquery.userId.eq(userId),
                                maxIdSubquery.deletedAt.isNull,
                            ),
                    ),
                )
                .fetch()
                .associate { it.get(latestPhotoFolder.folderId)!! to it.get(latestPhoto.mediaId)!! }
        } else {
            emptyMap()
        }

        return folderStats.map { tuple ->
            val folderId = tuple.get(folder.id)!!
            FolderStats(
                folderId = folderId,
                name = tuple.get(folder.name)!!,
                coverMediaId = coverMap[folderId],
                photoCount = tuple.get(photoImage.id.count())!!,
            )
        }
    }
}
