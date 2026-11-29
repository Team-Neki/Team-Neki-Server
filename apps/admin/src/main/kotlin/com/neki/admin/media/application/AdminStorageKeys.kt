package com.neki.admin.media.application

import com.neki.domain.media.dto.MediaQuery
import com.neki.domain.media.models.Media
import com.neki.domain.media.service.MediaService
import org.springframework.stereotype.Service

/**
 * 어드민 화면에 내려줄 이미지 storageKey 를 찾는다.
 * URL 은 만들지 않는다. 화면이 apps/api 의 공개 경로 /file/image/{storageKey} 로 조립하므로 도메인이 바뀌어도 응답은 그대로다.
 */
@Service
class AdminStorageKeys(private val mediaService: MediaService) {

    /**
     * 업로드가 확인된(UPLOADED) 미디어만 담는다. 그 밖의 mediaId 는 결과에 없다.
     */
    fun of(mediaIds: Collection<Long>): Map<Long, String> {
        if (mediaIds.isEmpty()) return emptyMap()
        val medias: List<Media> =
            mediaService.getActiveMedias(
                MediaQuery.GetMediaMetadataList(ownerId = null, mediaIds = mediaIds.distinct()),
            )
        return medias.associate { it.id!! to it.storageKey }
    }
}
