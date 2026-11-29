package com.neki.admin.media.application

import com.neki.core.properties.AppProperties
import com.neki.domain.media.dto.MediaQuery
import com.neki.domain.media.models.Media
import com.neki.domain.media.service.MediaService
import org.springframework.stereotype.Service

/**
 * 어드민 화면의 이미지 URL 을 만든다. admin 은 이미지를 직접 서빙하지 않고 apps/api 의 공개 경로 /file/image/{storageKey} 를 쓴다.
 */
@Service
class AdminImageUrls(private val mediaService: MediaService, private val appProperties: AppProperties) {

    /**
     * 업로드가 확인된(UPLOADED) 미디어만 URL 을 만든다. 그 밖의 mediaId 는 결과에 없다.
     */
    fun of(mediaIds: Collection<Long>): Map<Long, String> {
        if (mediaIds.isEmpty()) return emptyMap()
        val medias: List<Media> =
            mediaService.getActiveMedias(
                MediaQuery.GetMediaMetadataList(ownerId = null, mediaIds = mediaIds.distinct()),
            )
        return medias.associate { it.id!! to "${appProperties.server.url}$IMAGE_PATH${it.storageKey}" }
    }

    companion object {
        private const val IMAGE_PATH = "/file/image/"
    }
}
