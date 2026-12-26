package com.neki.api.media.api.dto

import com.neki.api.media.application.dto.MediaResult
import com.neki.domain.media.dto.MediaQuery
import org.springframework.core.io.InputStreamResource
import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import java.util.concurrent.TimeUnit

/**
 * fileName       : FileConverter
 * author         : koo
 * date           : 2026. 7. 21.
 * description    : File api layer converter
 */
object FileConverter {
    @Component
    class RequestConverter {
        fun toGetImageByKeyQuery(objectKey: String): MediaQuery.GetImageByKey =
            MediaQuery.GetImageByKey(objectKey = objectKey)
    }

    @Component
    class ResponseConverter {
        // InputStreamResource 는 ResourceHttpMessageConverter 가 응답으로 복사한 뒤 닫는다.
        // 길이를 스스로 알 수 없는 Resource 라 Content-Length 는 여기서 넣는다 (빠지면 chunked 로 나감)
        fun toImageResponse(result: MediaResult.GetImageByKey): ResponseEntity<InputStreamResource> =
            ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(result.contentType))
                .cacheControl(CacheControl.maxAge(CACHE_MAX_AGE_SECONDS, TimeUnit.SECONDS))
                .contentLength(result.binary.size)
                .body(InputStreamResource(result.binary.content))

        companion object {
            private const val CACHE_MAX_AGE_SECONDS = 86400L // 24시간
        }
    }
}
