package com.neki.admin.media.application

import com.neki.admin.media.application.dto.AdminMediaResult
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.media.dto.MediaCommand
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.MediaUploadTickets
import com.neki.domain.media.service.MediaService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AdminMediaUploadFacade(private val mediaService: MediaService) {
    @Transactional
    fun issueTickets(command: MediaCommand.GenerateUploadTicket): AdminMediaResult.UploadTicket {
        if (command.items.any { it.mediaType !in ALLOWED_MEDIA_TYPES || it.contentType !in ALLOWED_CONTENT_TYPES }) {
            throw BusinessException(ResultCode.INVALID_PARAMETER)
        }
        val tickets: MediaUploadTickets = mediaService.issueUploadTickets(command)
        return AdminMediaResult.UploadTicket(
            method = tickets.firstTicket().method,
            expiresAt = tickets.firstTicket().expiresAt,
            items = tickets.tickets.map { (media, ticket) ->
                AdminMediaResult.UploadTicket.Item(media.storageKey, ticket.url, ticket.contentType)
            },
        )
    }

    companion object {
        private val ALLOWED_MEDIA_TYPES: Set<MediaType> = setOf(MediaType.LOGO, MediaType.POSE)

        // 이미지는 서버가 S3 에서 받아 프록시하므로 큰 원본 PNG 는 S3 커넥션 풀과 Tomcat 스레드를 고갈시킨다(staging 2026-11-15).
        // 어드민 웹은 항상 WebP 로 변환해 올린다. 서버는 티켓에 선언하는 Content-Type 만 제한한다.
        // presigned PUT 은 Content-Type 헤더 값만 서명하므로 실제 바이트의 형식과 크기는 확인하지 않는다(크기 상한은 후속)
        private val ALLOWED_CONTENT_TYPES: Set<String> = setOf("image/webp")
    }
}
