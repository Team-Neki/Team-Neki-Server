package com.neki.domain.photo.client

import com.neki.domain.photo.models.MediaAvailability
import com.neki.domain.photo.models.MediaMetadata

/**
 * fileName       : MediaClient
 * author         : koo
 * date           : 2026. 1. 2. 오후 11:58
 * description    : Media Client 호출을 위한 인터페이스
 */
interface MediaClient {

    fun getMediaMetadata(ownerId: Long, mediaId: Long): MediaMetadata

    fun getMediaMetadata(ownerId: Long, mediaIds: List<Long>): List<MediaMetadata>

    fun deleteMedias(ownerId: Long, mediaIds: List<Long>)

    /**
     * 여러 media가 object storage에 정상적으로 저장되었는지 확인
     * @return mediaId와 가용 여부의 Map
     */
    fun verifyMediasUploaded(ownerId: Long, mediaIds: List<Long>): Map<Long, MediaAvailability>

    /**
     * 보상 트랜잭션: 여러 media 상태를 INITIATED로 롤백
     * PhotoImage 저장 실패 시 호출
     */
    fun rollbackMediasUploaded(ownerId: Long, mediaIds: List<Long>)

    /**
     * 공유 토큰 검증 후 받은 사람(userId) 소유 media id. 같은 사진을 이미 확보했으면 그 media 를 재사용한다.
     * 404 SHARE_NOT_FOUND / 410 SHARE_EXPIRED. 트랜잭션 밖에서 호출할 것
     */
    fun copySharedMedia(userId: Long, token: String): Long
}
