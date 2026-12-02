package com.neki.api.media.api.controller

import com.neki.api.common.api.document.RequiresSecurity
import com.neki.api.media.api.dto.MediaConverter
import com.neki.api.media.api.dto.MediaRequest
import com.neki.api.media.api.dto.MediaResponse
import com.neki.api.media.api.dto.ShareConverter
import com.neki.api.media.api.dto.ShareLinkRequest
import com.neki.api.media.api.dto.ShareLinkResponse
import com.neki.api.media.application.GenerateQrDumpUploadTicketUseCase
import com.neki.api.media.application.GenerateUploadTicketUseCase
import com.neki.api.media.application.IssueShareLinkUseCase
import com.neki.api.media.application.ViewSharedImageUseCase
import com.neki.api.media.application.dto.MediaResult
import com.neki.api.media.application.dto.ShareResult
import com.neki.core.api.dto.BaseResponse
import com.neki.domain.media.dto.MediaCommand
import com.neki.domain.media.dto.ShareCommand
import com.neki.domain.media.dto.ShareQuery
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.bind.annotation.RestController

/**
 * fileName       : MediaController
 * author         : koo
 * date           : 2026. 1. 2. 오후 7:34
 * description    : Media api endpoint
 * - 공유 이미지 조회(GET/HEAD /api/media/shares/{token})만 인증 없이 열려 있다 (SecurityConfig). 나머지는 @RequiresSecurity.
 * - HEAD 는 별도 매핑으로 링크·사진 검증과 공통 헤더만 내려준다. GET 자동 처리에 맡기면 이미지를 끝까지 읽는다.
 */
@Tag(name = "MediaController", description = "미디어 업로드 · 사진 공유 링크 API")
@RestController
@RequestMapping("/api/media")
class MediaController(
    private val generateUploadTicketUseCase: GenerateUploadTicketUseCase,
    private val generateQrDumpUploadTicketUseCase: GenerateQrDumpUploadTicketUseCase,
    private val issueShareLinkUseCase: IssueShareLinkUseCase,
    private val viewSharedImageUseCase: ViewSharedImageUseCase,
    private val requestConverter: MediaConverter.RequestConverter,
    private val responseConverter: MediaConverter.ResponseConverter,
    private val shareRequestConverter: ShareConverter.RequestConverter,
    private val shareResponseConverter: ShareConverter.ResponseConverter,
) {

    @Operation(
        summary = "미디어 업로드 ticket 발급",
        description = """
            미디어 업로드를 위한 ticket을 발급받습니다.
            Binary를 body에 담아 발급받은 uploadTicket URL로 PUT 요청을 하면 됩니다.

            Workflow:
            1. 이 API를 호출하여 업로드 ticket 발급
            2. 각 ticket의 uploadTicket URL로 파일 업로드 (S3 직접 업로드)
            3. POST /api/photos API 호출하여 메타데이터 등록

            mediaType:
            * USER_PROFILE("user-profiles") : 사용자 프로필
            * PHOTO_BOOTH("photo-booth") : 인생네컷
            * ATTACHMENT("attachments") : 확장성을 고려한 첨부 이미지
            * LOGO("logo") : 로고
            * POSE("pose") : 포즈
            * TEMP("temp") : 업로드 검증, 테스트 등

            contentType:
            * image/jpeg
            * image/png
        """,
    )
    @RequiresSecurity
    @PostMapping("/upload")
    fun generateUploadTicket(
        @AuthenticationPrincipal(expression = "id") ownerId: Long,
        @Valid @RequestBody request: MediaRequest.UploadTicket,
    ): BaseResponse<MediaResponse.UploadTicket> {
        val command: MediaCommand.GenerateUploadTicket = requestConverter.toGenerateUploadTicketCommand(
            ownerId,
            request,
        )

        val result: MediaResult.GenerateUploadTicket = generateUploadTicketUseCase.execute(command)

        val response: MediaResponse.UploadTicket = responseConverter.toUploadTicketResponse(result)

        return BaseResponse(data = response)
    }

    @Operation(
        summary = "QR 파싱 실패 HTML 덤프 업로드 ticket 발급",
        description = """
            QR 페이지 파싱에 실패했을 때 원본 HTML을 S3에 올리기 위한 ticket을 발급받습니다.
            Request body는 없습니다.

            Workflow:
            1. 이 API를 호출하여 업로드 ticket 발급
            2. uploadTicket URL로 raw HTML을 body에 담아 PUT 요청 (S3 직접 업로드). 별도 등록 API는 없습니다.

            주의:
            * PUT 요청의 Content-Type 헤더는 응답의 contentType 값과 정확히 같아야 합니다. 다르면 S3가 403을 반환합니다.
            * 원본 QR URL은 HTML 맨 앞에 <!-- source: {qrUrl} --> 형태로 붙여 올려주세요.
        """,
    )
    @RequiresSecurity
    @PostMapping("/qr-dumps/upload")
    fun generateQrDumpUploadTicket(
        @AuthenticationPrincipal(expression = "id") ownerId: Long,
    ): BaseResponse<MediaResponse.QrDumpUploadTicket> {
        val command: MediaCommand.GenerateQrDumpUploadTicket =
            requestConverter.toGenerateQrDumpUploadTicketCommand(ownerId)

        val result: MediaResult.GenerateQrDumpUploadTicket = generateQrDumpUploadTicketUseCase.execute(command)

        val response: MediaResponse.QrDumpUploadTicket = responseConverter.toQrDumpUploadTicketResponse(result)

        return BaseResponse(data = response)
    }

    @Operation(
        summary = "사진 공유 링크 발급",
        description = """내 사진의 공유 링크를 발급합니다. storageKey 는 사진 목록·상세 응답의 storageKey 입니다.
            링크는 기본 7일 뒤 만료됩니다(설정 app.share.expiration).
            같은 사진에 아직 만료되지 않은 링크가 있으면 같은 토큰을 돌려주고 만료를 지금부터 다시 7일로 연장합니다.
            url 은 공유 웹페이지 주소({app.share.web-url}/s/{token}[?{app.share.web-url-query}], 카톡 전송용)입니다.
            staging 은 ?env=dev 가 붙어 웹페이지가 개발 백엔드를 호출합니다.
            이미지 바이너리는 로그인 없이 GET /api/media/shares/{token} 으로 받습니다(웹페이지가 호출).
            내 인생네컷 사진이 아니거나 없는(삭제된) 사진이면 400 D-04 를 반환합니다.
            토큰 없이 호출하면 403 D-996 을 반환합니다.""",
    )
    @RequiresSecurity
    @PostMapping("/shares")
    fun issueShareLink(
        @AuthenticationPrincipal(expression = "id") userId: Long,
        @Valid @RequestBody request: ShareLinkRequest.IssueShareLink,
    ): BaseResponse<ShareLinkResponse.IssueShareLink> {
        val command: ShareCommand.IssueShareLink = shareRequestConverter.toIssueShareLinkCommand(userId, request)

        val result: ShareResult.IssueShareLink = issueShareLinkUseCase.execute(command)

        val response: ShareLinkResponse.IssueShareLink = shareResponseConverter.toIssueShareLinkResponse(result)

        return BaseResponse(data = response)
    }

    @Operation(
        summary = "공유 이미지 조회",
        description = """공유 토큰으로 사진 이미지를 조회합니다. 인증이 필요 없습니다.
            공유 웹페이지(/s/{token})와 og:image 가 이 주소를 호출합니다.

            - 200: 이미지 바이너리. X-Share-Expires-At 헤더에 링크 만료 일시(ISO-8601, +09:00)를 담습니다.
              Cache-Control 은 max-age=min(남은 시간, 캐시 상한), private 입니다. 캐시 상한은 기본 1시간(설정 app.share.cache-max-age)입니다.
            - 404 (D-19): 토큰 형식이 틀렸거나 없는 토큰입니다.
            - 410 (D-20): 만료된 링크이거나, 사진이 삭제됐거나, 공유한 사용자가 탈퇴했습니다.""",
    )
    @GetMapping("/shares/{token}")
    fun viewSharedImage(@PathVariable token: String): ResponseEntity<ByteArray> {
        val query: ShareQuery.ViewSharedImage = shareRequestConverter.toViewSharedImageQuery(token)

        val result: ShareResult.ViewSharedImage = viewSharedImageUseCase.execute(query)

        val response: ResponseEntity<ByteArray> = shareResponseConverter.toSharedImageResponse(result)

        return response
    }

    @Operation(
        summary = "공유 이미지 상태 확인 (HEAD)",
        description = """GET 과 같은 상태코드(200/404/410)와 X-Share-Expires-At, Cache-Control 헤더를 body 없이 돌려줍니다.
            이미지를 읽지 않으므로 Content-Type/Content-Length 는 없습니다. 공유 웹페이지가 이미지를 부르기 전에 호출합니다.""",
    )
    @RequestMapping("/shares/{token}", method = [RequestMethod.HEAD])
    fun headSharedImage(@PathVariable token: String): ResponseEntity<Void> {
        val query: ShareQuery.HeadSharedImage = shareRequestConverter.toHeadSharedImageQuery(token)

        val result: ShareResult.HeadSharedImage = viewSharedImageUseCase.execute(query)

        val response: ResponseEntity<Void> = shareResponseConverter.toSharedImageHeadResponse(result)

        return response
    }
}
