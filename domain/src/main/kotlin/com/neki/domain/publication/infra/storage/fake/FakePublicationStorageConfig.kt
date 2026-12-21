package com.neki.domain.publication.infra.storage.fake

import com.neki.domain.publication.external.PublicationStorage
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import java.util.concurrent.ConcurrentHashMap

/**
 * 테스트용 발행 저장소. 올린 객체를 메모리에 두고, failure 를 넣으면 업로드가, headFailure 를 넣으면 HEAD 가 그 예외로 실패한다.
 */
@Profile("test")
@Configuration
class FakePublicationStorageConfig {

    @Bean
    fun fakePublicationStorage(): PublicationStorage = FakePublicationStorageAdapter()
}

class FakePublicationStorageAdapter : PublicationStorage {

    class StoredObject(val body: ByteArray, val contentType: String, val sha256: String)

    val objects = ConcurrentHashMap<String, StoredObject>()

    @Volatile
    var failure: RuntimeException? = null

    @Volatile
    var headFailure: RuntimeException? = null

    override fun put(key: String, body: ByteArray, contentType: String, sha256: String) {
        failure?.let { throw it }
        objects[key] = StoredObject(body, contentType, sha256)
    }

    override fun headSha256(key: String): String? {
        headFailure?.let { throw it }
        return objects[key]?.sha256
    }

    fun clear() {
        objects.clear()
        failure = null
        headFailure = null
    }
}
