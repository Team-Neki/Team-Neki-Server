package com.neki.domain.media.infra.storage.fake

import com.neki.domain.media.external.MediaStorage
import com.neki.domain.media.models.MediaRef
import com.neki.domain.media.models.MediaStorageUploadTicket
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.StoredObject
import com.neki.domain.media.models.StoredObjectStream
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * fileName       : FakeMediaStorageConfig
 * author         : koo
 * date           : 2026. 1. 8. 오후 6:32
 * description    : test를 위한 Media Storage Config
 */
@Profile("test")
@Configuration
class FakeMediaStorageConfig {

    @Bean
    fun fakeMediaStorage(): MediaStorage = FakeMediaStorageAdapter()
}

class FakeMediaStorageAdapter : MediaStorage {

    private val storage = ConcurrentHashMap<String, ByteArray>()
    private val fetchCount = ConcurrentHashMap<String, Int>()
    private var onFetchCallback: (() -> Unit)? = null

    override fun deleteByKey(key: String) {
        storage.remove(key)
    }

    override fun findByKey(key: String): String = "https://fake-storage.test/$key"

    override fun fetchBinaryByKey(key: String): ByteArray {
        fetchCount.compute(key) { _, count -> (count ?: 0) + 1 }
        onFetchCallback?.invoke()
        return storage[key] ?: ByteArray(0)
    }

    override fun openBinaryByKey(key: String): StoredObjectStream {
        val data: ByteArray = fetchBinaryByKey(key)
        return StoredObjectStream(data.size.toLong(), data.inputStream())
    }

    override fun findAll(prefix: String): List<MediaRef> = storage.keys
        .filter { it.startsWith(prefix) }
        .map { MediaRef(key = it, url = findByKey(it), type = MediaType.PHOTO_BOOTH) }

    override fun exists(key: String): Boolean = true

    // exists 가 항상 true 인 것과 같은 전제로, 넣어 둔 데이터가 없으면 키 확장자 형식의 작은 이미지가 있다고 본다
    override fun inspect(key: String): StoredObject? {
        val data: ByteArray = storage[key] ?: return StoredObject(FAKE_SIZE, fakeHead(key))
        return StoredObject(data.size.toLong(), data.copyOf(minOf(data.size, StoredObject.HEAD_BYTES)))
    }

    private fun fakeHead(key: String): ByteArray = when (key.substringAfterLast('.').lowercase()) {
        "webp" -> "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
        "png" -> byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        "jpg", "jpeg" -> byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        else -> ByteArray(0)
    }

    override fun generateUploadTicket(key: String, contentType: String): MediaStorageUploadTicket =
        MediaStorageUploadTicket(
            url = "https://fake-storage.test/upload/$key",
            method = "PUT",
            expiresAt = Instant.now().plusSeconds(3600),
            contentType = contentType,
        )

    // 테스트용 메서드
    fun putTestData(key: String, data: ByteArray) {
        storage[key] = data
    }

    fun clearTestData() {
        storage.clear()
        fetchCount.clear()
        onFetchCallback = null
    }

    fun getFetchCount(key: String): Int = fetchCount[key] ?: 0

    fun getTotalFetchCount(): Int = fetchCount.values.sum()

    fun onFetch(callback: () -> Unit) {
        onFetchCallback = callback
    }

    companion object {
        private const val FAKE_SIZE = 1024L
    }
}
