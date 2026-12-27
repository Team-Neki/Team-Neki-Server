package com.neki.admin.publication.infra.workflow

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.publication.external.PublicationRunner
import com.neki.domain.publication.models.PublicationFeature
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.body
import java.net.http.HttpClient
import java.time.Duration

/**
 * Prefect(Team-Neki-Workflow) 의 `<feature>-publish` deployment 에 flow run 을 만든다. flow 가 apps/batch 의
 * 발행 잡을 k8s Job 으로 띄우고, 잡이 S3 업로드와 발행 이력을 맡는다.
 *
 * Prefect API 는 클러스터 밖에 열려 있지 않고 인증도 없다. admin-api 파드가 클러스터 안 서비스 주소로 부른다.
 * 로컬에서는 그 주소가 풀리지 않아 503 D-24 가 된다(운영 Prefect 를 로컬에서 실수로 부르지 않는다).
 */
@Profile("!test")
@Component
class PrefectPublicationRunner(@Value("\${admin.publication.prefect-api-url}") apiUrl: String) : PublicationRunner {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    private val client: RestClient = RestClient.builder()
        .baseUrl(apiUrl)
        // admin 에는 jackson-xml 이 있어 지정하지 않으면 Map 본문을 XML 로 보낸다
        .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
        .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
        .requestFactory(
            JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build())
                .apply { setReadTimeout(READ_TIMEOUT) },
        )
        .build()

    override fun requestPublish(feature: PublicationFeature, version: Int, actorId: Long?): String {
        // e.g. dictionary-publish. flow 이름과 deployment 이름이 같다
        val name = "${feature.name.lowercase()}-publish"
        return try {
            val deployment: IdResponse = client.get().uri("/deployments/name/{flow}/{deployment}", name, name)
                .retrieve().body<IdResponse>()!!
            client.post().uri("/deployments/{id}/create_flow_run", deployment.id)
                .body(mapOf("parameters" to mapOf("version" to version, "actor_id" to actorId)))
                .retrieve().body<IdResponse>()!!.id
        } catch (e: RestClientException) {
            log.error("[PUBLICATION] run request failed feature={} version={}", feature, version, e)
            throw BusinessException(ResultCode.PUBLICATION_REQUEST_FAILED)
        }
    }

    data class IdResponse(val id: String)

    companion object {
        private val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(3)
        private val READ_TIMEOUT: Duration = Duration.ofSeconds(10)
    }
}
