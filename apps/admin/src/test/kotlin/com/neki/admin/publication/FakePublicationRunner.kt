package com.neki.admin.publication

import com.neki.domain.publication.external.PublicationRunner
import com.neki.domain.publication.models.PublicationFeature
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 테스트용 발행 실행기. 요청을 기록만 하고, failure 를 넣으면 그 예외로 실패한다.
 */
@Profile("test")
@Component
class FakePublicationRunner : PublicationRunner {

    data class Request(val feature: PublicationFeature, val version: Int, val actorId: Long?)

    val requests = CopyOnWriteArrayList<Request>()

    @Volatile
    var failure: RuntimeException? = null

    override fun requestPublish(feature: PublicationFeature, version: Int, actorId: Long?): String {
        failure?.let { throw it }
        requests += Request(feature, version, actorId)
        return "run-${requests.size}"
    }

    fun clear() {
        requests.clear()
        failure = null
    }
}
