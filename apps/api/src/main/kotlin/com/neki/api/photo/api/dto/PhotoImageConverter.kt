package com.neki.api.photo.api.dto

import com.neki.api.photo.application.dto.PhotoImageResult
import com.neki.core.domain.vo.Pagination
import com.neki.core.domain.vo.SortOrder
import com.neki.core.properties.AppProperties
import com.neki.domain.photo.dto.PhotoImageCommand
import com.neki.domain.photo.dto.PhotoImageQuery
import org.springframework.stereotype.Component

/**
 * fileName       : PhotoImageConverter
 * author         : koo
 * date           : 2026. 7. 21.
 * description    : PhotoImage api layer converter
 */
object PhotoImageConverter {
    @Component
    class RequestConverter {
        fun toUploadPhotoCommand(userId: Long, request: PhotoImageRequest.UploadPhoto) = PhotoImageCommand.UploadPhoto(
            userId = userId,
            folderId = request.folderId,
            uploads = request.uploads.map { item ->
                PhotoImageCommand.UploadPhoto.Item(
                    mediaId = item.mediaId!!,
                    uploadMethod = item.uploadMethod,
                    memo = item.memo,
                    capturedAt = item.capturedAt,
                )
            },
            favorite = request.favorite ?: false,
        )

        fun toSaveSharedPhotoCommand(userId: Long, request: PhotoImageRequest.SaveSharedPhoto) =
            PhotoImageCommand.SaveSharedPhoto(
                userId = userId,
                token = request.token!!,
                folderId = request.folderId,
            )

        fun toGetPhotosQuery(
            userId: Long,
            folderId: Long?,
            page: Int,
            size: Int,
            sortOrder: SortOrder,
        ): PhotoImageQuery.GetPhotos = PhotoImageQuery.GetPhotos(
            userId = userId,
            folderId = folderId,
            pagination = Pagination(page = page, size = size, sortOrder = sortOrder),
        )

        fun toGetPhotoQuery(userId: Long, photoId: Long): PhotoImageQuery.GetPhoto = PhotoImageQuery.GetPhoto(
            userId = userId,
            photoId = photoId,
        )

        fun toDeletePhotosCommand(userId: Long, request: PhotoImageRequest.DeletePhotos) =
            PhotoImageCommand.DeletePhotos(
                userId = userId,
                photoIds = request.photoIds,
            )

        @Deprecated(message = "PUT API 변경 후 제거")
        fun toUpdatePhotoCommand(userId: Long, photoId: Long, request: PhotoImageRequest.UpdatePhoto) =
            PhotoImageCommand.UpdatePhoto(
                userId = userId,
                photoId = photoId,
                memo = request.memo,
            )

        fun toPutPhotoCommand(userId: Long, photoId: Long, request: PhotoImageRequest.UpdatePhoto) =
            PhotoImageCommand.PutPhoto(
                userId = userId,
                photoId = photoId,
                memo = request.memo,
                capturedAt = request.capturedAt,
            )
    }

    @Component
    class ResponseConverter(private val appProperties: AppProperties) {
        companion object {
            private const val IMAGE_URL_PATH = "/file/image/"
        }

        fun toGetPhotosResponse(result: PhotoImageResult.GetPhotos): PhotoImageResponse.GetPhotos =
            PhotoImageResponse.GetPhotos(
                totalCount = result.totalCount,
                items = result.photos.map {
                    PhotoImageResponse.GetPhotos.Item(
                        photoId = it.photoId,
                        storageKey = it.storageKey,
                        imageUrl = toImageUrl(it.storageKey),
                        favorite = it.favorite,
                        contentType = it.contentType,
                        width = it.width,
                        height = it.height,
                        memo = it.memo,
                        createdAt = it.createdAt,
                    )
                },
                hasNext = result.hasNext,
            )

        fun toGetPhotoResponse(result: PhotoImageResult.GetPhoto): PhotoImageResponse.GetPhoto =
            PhotoImageResponse.GetPhoto(
                photoId = result.photoId,
                storageKey = result.storageKey,
                imageUrl = toImageUrl(result.storageKey),
                favorite = result.favorite,
                contentType = result.contentType,
                width = result.width,
                height = result.height,
                memo = result.memo,
                createdAt = result.createdAt,
                capturedAt = result.capturedAt,
            )

        fun toGetFavoriteSummaryResponse(
            result: PhotoImageResult.GetFavoriteSummary,
        ): PhotoImageResponse.GetFavoriteSummary = PhotoImageResponse.GetFavoriteSummary(
            latestImageUrl = result.storageKey?.let { toImageUrl(it) },
            totalCount = result.totalCount,
        )

        private fun toImageUrl(storageKey: String): String = "${appProperties.server.url}$IMAGE_URL_PATH$storageKey"
    }
}
