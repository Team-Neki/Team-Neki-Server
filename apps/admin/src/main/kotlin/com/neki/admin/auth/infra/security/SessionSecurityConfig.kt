package com.neki.admin.auth.infra.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.savedrequest.NullRequestCache
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher

@Configuration
class SessionSecurityConfig {
    @Bean
    fun sessionSecurityFilterChain(
        http: HttpSecurity,
        oidcUsers: SessionOidcUserService,
        authorization: SessionAuthorizationManager,
        responses: SessionSecurityResponses,
    ): SecurityFilterChain = http
        // 브라우저는 Next 서버만 호출하고 Next가 서버 간 요청으로 중계한다. 다른 사이트의 변경 요청은
        // SameSite=Lax 세션 쿠키가 막으므로 CSRF 토큰을 쓰지 않는다. 대신 상태 변경은 GET으로 받지 않는다.
        .csrf { it.disable() }
        .authorizeHttpRequests {
            it.requestMatchers("$AUTHORIZATION_PATH/*", CALLBACK_PATH).permitAll()
            // Prometheus 수집과 probe 용. Service 가 ClusterIP 이고 Next 는 /admin/** 만 중계하므로 외부에 열리지 않는다.
            it.requestMatchers(HttpMethod.GET, "/actuator/health/**", "/actuator/prometheus").permitAll()
            // prod 는 springdoc 을 끄므로 이 경로는 404 다. local·staging 에서만 문서가 열린다.
            it.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
            it.requestMatchers(HttpMethod.GET, "/admin/auth/me").authenticated()
            it.requestMatchers(HttpMethod.POST, "/admin/auth/logout").authenticated()
            it.requestMatchers("/admin/**").access(authorization)
            it.anyRequest().denyAll()
        }
        .oauth2Login {
            // 어드민 경로는 모니터링과 HTTP route 를 API 와 나누려고 /admin 아래에 모은다. 로그인 시작과 콜백도 같다.
            it.authorizationEndpoint { endpoint -> endpoint.baseUri(AUTHORIZATION_PATH) }
            it.redirectionEndpoint { endpoint -> endpoint.baseUri(CALLBACK_PATH) }
            it.userInfoEndpoint { endpoint -> endpoint.oidcUserService(oidcUsers) }
            // 로그인은 브라우저 이동이므로 JSON 대신 어드민 웹 첫 화면으로 보낸다.
            // 내부 Service host가 브라우저로 노출되지 않도록 동일 origin의 상대 경로를 전달한다.
            it.successHandler { _, response, _ ->
                response.status = 302
                response.setHeader("Location", LOGIN_SUCCESS_PATH)
            }
            it.failureHandler(responses)
        }
        .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED) }
        .requestCache { it.requestCache(NullRequestCache()) }
        .exceptionHandling {
            it.authenticationEntryPoint(responses)
            it.accessDeniedHandler(responses)
        }
        .logout {
            // CSRF를 끄면 logoutUrl은 GET도 받으므로 POST만 허용한다.
            it.logoutRequestMatcher(
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/admin/auth/logout"),
            )
            it.invalidateHttpSession(true)
            it.clearAuthentication(true)
            it.deleteCookies("ADMINSESSION")
            it.logoutSuccessHandler(responses)
        }
        .build()

    companion object {
        private const val AUTHORIZATION_PATH = "/admin/oauth2/authorization"
        private const val CALLBACK_PATH = "/admin/login/oauth2/code/*"
        private const val LOGIN_SUCCESS_PATH = "/"
    }
}
