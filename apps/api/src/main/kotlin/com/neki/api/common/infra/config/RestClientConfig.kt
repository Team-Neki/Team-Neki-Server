package com.neki.api.common.infra.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient
import java.time.Duration

/**
 * fileName       : RestClientConfig
 * author         : darren
 * date           : 2025. 12. 28. 23:43
 * description    : RestClient Bean 등록
 *
 * 외부 호출(Kakao/Apple OIDC, Discord 웹훅)이 응답하지 않을 때 요청 스레드가 무한정 묶이지 않도록 timeout 을 건다.
 * 기본값은 연결, 응답 모두 제한이 없다.
 */
@Configuration
class RestClientConfig {

    @Bean
    fun restClient(): RestClient {
        val httpClient: HttpClient = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build()
        val requestFactory = JdkClientHttpRequestFactory(httpClient)
        requestFactory.setReadTimeout(READ_TIMEOUT)
        return RestClient.builder()
            .requestFactory(requestFactory)
            .build()
    }

    companion object {
        private val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(2)
        private val READ_TIMEOUT: Duration = Duration.ofSeconds(5)
    }
}
