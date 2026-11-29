package com.neki.admin.auth.infra.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.core.api.dto.BaseResponse
import com.neki.core.code.ResultCode
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.AuthenticationServiceException
import org.springframework.security.core.Authentication
import org.springframework.security.core.AuthenticationException
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.security.web.authentication.AuthenticationFailureHandler
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler
import org.springframework.stereotype.Component

@Component
class SessionSecurityResponses(private val mapper: ObjectMapper) :
    AuthenticationEntryPoint,
    AccessDeniedHandler,
    AuthenticationFailureHandler,
    LogoutSuccessHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        exception: AuthenticationException,
    ) {
        if (exception.hasDatabaseCause()) {
            log.error("[DATABASE_ERROR] admin authorization failed", exception)
            write(response, 503, ResultCode.ERROR, ResultCode.ERROR.message)
        } else {
            write(response, 401, ResultCode.SECURITY_ERROR, "로그인이 필요합니다.")
        }
    }

    override fun handle(request: HttpServletRequest, response: HttpServletResponse, exception: AccessDeniedException) =
        write(response, 403, ResultCode.ACCESS_DENIED_ERROR, "접근 권한이 없거나 요청 검증에 실패했습니다.")

    override fun onAuthenticationFailure(
        request: HttpServletRequest,
        response: HttpServletResponse,
        exception: AuthenticationException,
    ) {
        // 콜백은 브라우저 이동이므로 JSON 대신 어드민 웹 로그인 화면으로 보내고 실패 종류만 쿼리로 알린다.
        val error: String = if (exception.hasDatabaseCause()) {
            log.error("[DATABASE_ERROR] admin social login failed", exception)
            LOGIN_ERROR_UNAVAILABLE
        } else {
            // 원인 추적용으로 예외 종류와 OAuth2 error code 만 남긴다. 메시지·code·토큰은 남기지 않는다.
            val errorCode: String? = (exception as? OAuth2AuthenticationException)?.error?.errorCode
            log.warn("[AdminLogin] social login failed: type={}, error={}", exception.javaClass.simpleName, errorCode)
            LOGIN_ERROR_FAILED
        }
        response.status = 302
        response.setHeader("Cache-Control", "no-store")
        response.setHeader("Location", "$LOGIN_PAGE_PATH?error=$error")
    }

    override fun onLogoutSuccess(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authentication: Authentication?,
    ) = write(response, 200, ResultCode.SUCCESS, ResultCode.SUCCESS.message)

    private fun write(response: HttpServletResponse, status: Int, code: ResultCode, message: String) {
        response.status = status
        response.contentType = "application/json"
        response.characterEncoding = "UTF-8"
        response.setHeader("Cache-Control", "no-store")
        mapper.writeValue(response.outputStream, BaseResponse<Any>(resultCode = code.code, message = message))
    }

    private fun AuthenticationException.hasDatabaseCause(): Boolean =
        (this is AuthenticationServiceException || this is OAuth2AuthenticationException) &&
            generateSequence(cause) { it.cause }.any { it is DataAccessException }

    companion object {
        private const val LOGIN_PAGE_PATH = "/login"
        private const val LOGIN_ERROR_FAILED = "login_failed"
        private const val LOGIN_ERROR_UNAVAILABLE = "unavailable"
    }
}
