package com.neki.api.common.exception.handler

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletResponse
import java.io.IOException

class ExceptionHandlerTest {
    private val handler = ExceptionHandler()

    @Test
    fun logSendFailureIsRetryable() {
        val response = handler.businessExceptionHandler(BusinessException(ResultCode.LOG_SEND_FAILED))

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.statusCode)
        assertEquals(ResultCode.LOG_SEND_FAILED.code, response.body?.resultCode)
    }

    @Test
    fun unhandledExceptionAfterCommitWritesNoBody() {
        val committed = MockHttpServletResponse().apply { setCommitted(true) }

        val response = handler.exceptionHandler(IOException("S3 body read failed"), committed)

        assertNull(response)
    }

    @Test
    fun unhandledExceptionBeforeCommitReturnsErrorBody() {
        val response = handler.exceptionHandler(IllegalStateException("boom"), MockHttpServletResponse())

        assertEquals(HttpStatus.BAD_REQUEST, response?.statusCode)
        assertEquals(ResultCode.ERROR.code, response?.body?.resultCode)
    }

    @Test
    fun oversizedLogCanBeSplit() {
        val response = handler.businessExceptionHandler(BusinessException(ResultCode.LOG_PAYLOAD_TOO_LARGE))

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, response.statusCode)
        assertEquals(ResultCode.LOG_PAYLOAD_TOO_LARGE.code, response.body?.resultCode)
    }
}
