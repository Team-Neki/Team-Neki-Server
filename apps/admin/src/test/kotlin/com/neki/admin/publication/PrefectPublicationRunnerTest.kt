package com.neki.admin.publication

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.admin.publication.infra.workflow.PrefectPublicationRunner
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.publication.models.PublicationFeature
import com.sun.net.httpserver.HttpServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Prefect REST API 를 흉내 내는 로컬 서버로 어댑터가 보내는 요청(경로·본문)과 실패 변환을 본다.
 */
class PrefectPublicationRunnerTest {

    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val received = CopyOnWriteArrayList<String>()

    private fun runner(): PrefectPublicationRunner =
        PrefectPublicationRunner("http://127.0.0.1:${server.address.port}/api")

    private fun respond(path: String, status: Int, body: String) {
        server.createContext(path) { exchange ->
            val requestBody = exchange.requestBody.readAllBytes().toString(Charsets.UTF_8)
            received += "${exchange.requestMethod} ${exchange.requestURI} $requestBody".trim()
            val bytes = body.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
    }

    @AfterEach
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `deployment 를 이름으로 찾아 version 과 actor_id 를 넘겨 flow run 을 만들고 그 id 를 돌려준다`() {
        respond("/api/deployments/name/dictionary-publish/dictionary-publish", 200, """{"id":"dep-1","name":"x"}""")
        respond("/api/deployments/dep-1/create_flow_run", 201, """{"id":"run-9","state":{"type":"SCHEDULED"}}""")
        server.start()

        runner().requestPublish(PublicationFeature.DICTIONARY, 3, 12L) shouldBe "run-9"

        received[0] shouldBe "GET /api/deployments/name/dictionary-publish/dictionary-publish"
        received[1].substringBefore(" {") shouldBe "POST /api/deployments/dep-1/create_flow_run"
        ObjectMapper().readTree(received[1].substringAfter(" /api/deployments/dep-1/create_flow_run ")) shouldBe
            ObjectMapper().readTree("""{"parameters":{"version":3,"actor_id":12}}""")
    }

    @Test
    fun `deployment 가 없거나 Prefect 에 닿지 않으면 D-24 로 바꾼다`() {
        respond("/api/deployments/name/dictionary-publish/dictionary-publish", 404, """{"detail":"Not found"}""")
        server.start()

        shouldThrow<BusinessException> { runner().requestPublish(PublicationFeature.DICTIONARY, 3, 12L) }
            .resultCode shouldBe ResultCode.PUBLICATION_REQUEST_FAILED

        server.stop(0)
        shouldThrow<BusinessException> { runner().requestPublish(PublicationFeature.DICTIONARY, 3, 12L) }
            .resultCode shouldBe ResultCode.PUBLICATION_REQUEST_FAILED
    }
}
