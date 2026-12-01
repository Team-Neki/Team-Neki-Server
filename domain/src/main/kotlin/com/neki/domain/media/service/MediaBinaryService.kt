package com.neki.domain.media.service

import com.neki.domain.media.dto.MediaQuery
import com.neki.domain.media.external.DistributedLock
import com.neki.domain.media.external.MediaBinaryCache
import com.neki.domain.media.external.MediaStorage
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.StoredObjectStream
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * fileName       : MediaBinaryService
 * author         : koo
 * date           : 2026. 8. 3. 오전 1:14
 * description    : 미디어 바이너리 조회 도메인 서비스 (캐시 우선, cache miss 시 스토리지 조회)
 */
@Component
class MediaBinaryService(
    private val binaryCache: MediaBinaryCache,
    private val mediaStorage: MediaStorage,
    private val distributedLock: DistributedLock,
) {
    private val log: Logger = LoggerFactory.getLogger(javaClass)

    fun evict(media: Media) = binaryCache.evict(media.storageKey)

    /**
     * 미디어 바이너리 조회
     */
    fun getBinary(media: Media): ByteArray = getBinary(media.storageKey, media.mediaType)

    /**
     * object key로 바이너리를 연다 (key prefix로 미디어 타입 판별). 받은 쪽이 스트림을 닫아야 한다.
     * 캐싱 대상이 아닌 타입(photo-booth 원본 등)은 스토리지 스트림을 그대로 준다. 수 MB 원본을 heap 에 통째로 올리면
     * 요청이 몰릴 때 old 영역 승격과 full GC 가 이어지기 때문이다. 캐싱 대상은 지금처럼 캐시를 거친 바이트를 감싼다.
     */
    fun openBinaryByKey(query: MediaQuery.GetImageByKey): StoredObjectStream {
        val mediaType: MediaType? = MediaType.fromObjectKey(query.objectKey)
        if (mediaType?.cacheTtl == null) return mediaStorage.openBinaryByKey(query.objectKey)

        val binary: ByteArray = getBinary(query.objectKey, mediaType)
        return StoredObjectStream(binary.size.toLong(), binary.inputStream())
    }

    /**
     * 캐싱 대상이면 cache-aside, cache miss 시 분산 락으로 중복 스토리지 호출 방지
     */
    private fun getBinary(objectKey: String, mediaType: MediaType?): ByteArray {
        // 캐싱 대상이 아닌 타입은 스토리지에서 직접 조회
        val cacheTtl: Duration = mediaType?.cacheTtl ?: return mediaStorage.fetchBinaryByKey(objectKey)

        // cache를 조회하고 있다면 바로 반환
        binaryCache.get(objectKey)?.let {
            log.debug("[GetImage] Cache hit for key: $objectKey")
            return it
        }

        // cache가 없다면 lock을 획득하여 스토리지에서 데이터를 가져오고 캐싱
        return distributedLock.executeWithLock(objectKey) {
            fetchAndCache(objectKey, cacheTtl)
        }
            ?: binaryCache.get(objectKey) // 락 홀더가 채운 캐시 재확인
            ?: mediaStorage.fetchBinaryByKey(objectKey) // 락 미획득 + 캐시도 비어있으면 스토리지 직접 조회
    }

    private fun fetchAndCache(objectKey: String, cacheTtl: Duration): ByteArray {
        // lock 획득 후에도 캐시가 채워졌는지 재확인
        binaryCache.get(objectKey)?.let {
            log.debug("[GetImage] Cache hit after lock acquisition for key: $objectKey")
            return it
        }

        // 스토리지에서 이미지 바이너리 조회 후 캐싱
        log.debug("[GetImage] Fetching from storage for key: $objectKey")
        return mediaStorage.fetchBinaryByKey(objectKey).also {
            binaryCache.put(objectKey, it, cacheTtl)
        }
    }
}
