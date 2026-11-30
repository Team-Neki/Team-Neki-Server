package com.neki.api.e2e.media.share

import com.neki.core.code.ResultCode
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.ShareLink
import com.neki.domain.user.models.User
import io.kotest.matchers.longs.shouldBeBetween
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import io.restassured.RestAssured
import io.restassured.http.ContentType
import io.restassured.response.ExtractableResponse
import io.restassured.response.Response
import io.restassured.specification.RequestSpecification
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles
import java.time.Duration
import java.time.LocalDateTime

/**
 * fileName       : IssueShareLinkE2ETest
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : POST /api/media/shares E2E 테스트
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IssueShareLinkE2ETest : ShareE2ETestBase() {

    @LocalServerPort
    private var port: Int = 0

    private lateinit var accessToken: String
    private lateinit var testUser: User

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"

        val (user, token) = createTestUserAndToken()
        testUser = user
        accessToken = token
    }

    private fun issue(storageKey: String?, token: String? = accessToken): ExtractableResponse<Response> {
        val spec: RequestSpecification = RestAssured.given().contentType(ContentType.JSON)
        if (token != null) spec.header("Authorization", "Bearer $token")
        val body: Map<String, Any?> = if (storageKey == null) emptyMap() else mapOf("storageKey" to storageKey)
        return spec.body(body).`when`().post("/api/media/shares").then().extract()
    }

    @Nested
    @DisplayName("성공 케이스")
    inner class SuccessTests {

        @Test
        @DisplayName("소유한 사진을 공유하면 43자 토큰, 공유 웹페이지 url, 약 7일 뒤 만료를 돌려준다")
        fun givenOwnedPhoto_whenIssue_thenReturnsShareLink() {
            // given
            val (photo, _) = createSharablePhoto(testUser.id!!)

            // when
            val response: ExtractableResponse<Response> = issue(photo.storageKey)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            response.path<String>("resultCode") shouldBe ResultCode.SUCCESS.code
            val token: String = response.path("data.token")
            val url: String = response.path("data.url")
            val expiresAt: String = response.path("data.expiresAt")
            token.length shouldBe 43
            token shouldMatch Regex("^[A-Za-z0-9_-]+$")
            // test 프로필은 application.yaml 공통 값(web-url, 빈 web-url-query)을 그대로 써서 prod 와 같이 쿼리가 없다
            url shouldBe "https://neki-share.suitestudy.com/s/$token"
            expiresAt shouldMatch Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$")
            val diffSeconds: Long =
                Duration.between(LocalDateTime.now().plusDays(7), LocalDateTime.parse(expiresAt)).seconds
            diffSeconds.shouldBeBetween(-60, 60)
        }

        @Test
        @DisplayName("같은 사진을 다시 공유하면 같은 토큰을 돌려주고 행이 늘지 않는다")
        fun givenAlreadyShared_whenIssueAgain_thenReusesToken() {
            // given
            val (photo, _) = createSharablePhoto(testUser.id!!)
            val first: ExtractableResponse<Response> = issue(photo.storageKey)

            // when
            val second: ExtractableResponse<Response> = issue(photo.storageKey)

            // then
            second.path<String>("data.token") shouldBe first.path<String>("data.token")
            shareLinkRepository.count() shouldBe 1L
        }

        @Test
        @DisplayName("살아있는 링크를 다시 발급하면 같은 토큰을 주고 만료를 발급 시점부터 7일로 연장한다")
        fun givenAliveLink_whenIssueAgain_thenRenewsExpiration() {
            // given
            val (photo, _) = createSharablePhoto(testUser.id!!)
            val alive: ShareLink =
                saveShareLink(testUser.id!!, photo.storageKey, expiresAt = LocalDateTime.now().plusDays(1))

            // when
            val response: ExtractableResponse<Response> = issue(photo.storageKey)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            response.path<String>("data.token") shouldBe alive.token
            val expiresAt: LocalDateTime = LocalDateTime.parse(response.path<String>("data.expiresAt"))
            Duration.between(LocalDateTime.now().plusDays(7), expiresAt).seconds.shouldBeBetween(-60, 60)
            val stored: ShareLink = shareLinkRepository.findById(alive.id!!).get()
            stored.expiresAt shouldBe expiresAt
            shareLinkRepository.count() shouldBe 1L
        }

        @Test
        @DisplayName("만료된 링크만 있으면 새 토큰을 발급한다")
        fun givenOnlyExpiredLink_whenIssue_thenIssuesNewToken() {
            // given
            val (photo, _) = createSharablePhoto(testUser.id!!)
            val expired: ShareLink =
                saveShareLink(testUser.id!!, photo.storageKey, expiresAt = LocalDateTime.now().minusMinutes(1))

            // when
            val response: ExtractableResponse<Response> = issue(photo.storageKey)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            response.path<String>("data.token") shouldNotBe expired.token
            shareLinkRepository.count() shouldBe 2L
        }

        @Test
        @DisplayName("soft delete 된 링크만 있으면 새 토큰을 발급한다")
        fun givenOnlyDeletedLink_whenIssue_thenIssuesNewToken() {
            // given
            val (photo, _) = createSharablePhoto(testUser.id!!)
            val deleted: ShareLink =
                saveShareLink(testUser.id!!, photo.storageKey, deletedAt = LocalDateTime.now().minusMinutes(1))

            // when
            val response: ExtractableResponse<Response> = issue(photo.storageKey)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            response.path<String>("data.token") shouldNotBe deleted.token
        }

        @Test
        @DisplayName("앱 흐름: 사진 상세 응답의 storageKey 로 발급한다")
        fun givenPhotoDetailStorageKey_whenIssue_thenOk() {
            // given
            val (photo, _) = createSharablePhoto(testUser.id!!)
            val detail: ExtractableResponse<Response> = RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .`when`().get("/api/photos/${photo.id}").then().extract()
            val storageKey: String = detail.path("data.storageKey")

            // when
            val response: ExtractableResponse<Response> = issue(storageKey)

            // then
            storageKey shouldBe photo.storageKey
            response.statusCode() shouldBe HttpStatus.OK.value()
        }

        @Test
        @DisplayName("응답 body 에 storageKey 가 없다")
        fun givenOwnedPhoto_whenIssue_thenResponseHasNoStorageKey() {
            // given
            val (photo, media) = createSharablePhoto(testUser.id!!)

            // when
            val response: ExtractableResponse<Response> = issue(photo.storageKey)

            // then
            response.body().asString() shouldNotContain media.storageKey
            response.body().asString() shouldNotContain "/file/image"
        }
    }

    @Nested
    @DisplayName("실패 케이스")
    inner class FailureTests {

        @Test
        @DisplayName("타인 사진은 400 D-04")
        fun givenOthersPhoto_whenIssue_thenNotFound() {
            // given
            val (other, _) = createTestUserAndToken(email = "other-${System.nanoTime()}@example.com")
            val (photo, _) = createSharablePhoto(other.id!!)

            // when & then
            issueAndExpect(photo.storageKey, HttpStatus.BAD_REQUEST, ResultCode.NOT_FOUND)
            shareLinkRepository.count() shouldBe 0L
        }

        @Test
        @DisplayName("없는 사진은 400 D-04")
        fun givenMissingPhoto_whenIssue_thenNotFound() {
            issueAndExpect("photo-booth/missing.jpg", HttpStatus.BAD_REQUEST, ResultCode.NOT_FOUND)
        }

        @Test
        @DisplayName("삭제한 사진(DELETE /api/photos)은 400 D-04")
        fun givenDeletedPhoto_whenIssue_thenNotFound() {
            // given
            val (photo, _) = createSharablePhoto(testUser.id!!)
            deletePhotoByApi(accessToken, photo.id!!)

            // when & then
            issueAndExpect(photo.storageKey, HttpStatus.BAD_REQUEST, ResultCode.NOT_FOUND)
        }

        @Test
        @DisplayName("인생네컷(PHOTO_BOOTH)이 아닌 내 media 는 400 D-04")
        fun givenNonPhotoBoothMedia_whenIssue_thenNotFound() {
            // given
            val media: Media = createMedia(
                ownerId = testUser.id!!,
                storageKey = "user-profiles/${System.nanoTime()}.jpg",
                mediaType = MediaType.USER_PROFILE,
            )

            // when & then
            issueAndExpect(media.storageKey, HttpStatus.BAD_REQUEST, ResultCode.NOT_FOUND)
        }

        @Test
        @DisplayName("media 가 INITIATED 인 사진은 400 D-04")
        fun givenInitiatedMedia_whenIssue_thenNotFound() {
            // given
            val media: Media = createMedia(ownerId = testUser.id!!, status = MediaStatus.INITIATED)
            createPhoto(testUser.id!!, media.id!!)

            // when & then
            issueAndExpect(media.storageKey, HttpStatus.BAD_REQUEST, ResultCode.NOT_FOUND)
        }

        @Test
        @DisplayName("media 가 DELETED 인 사진은 400 D-04")
        fun givenDeletedMedia_whenIssue_thenNotFound() {
            // given
            val media: Media = createMedia(ownerId = testUser.id!!, status = MediaStatus.DELETED)
            createPhoto(testUser.id!!, media.id!!)

            // when & then
            issueAndExpect(media.storageKey, HttpStatus.BAD_REQUEST, ResultCode.NOT_FOUND)
        }

        @Test
        @DisplayName("인증이 없으면 기존 entryPoint 대로 403 D-996")
        fun givenNoAuth_whenIssue_thenForbidden() {
            // given
            val (photo, _) = createSharablePhoto(testUser.id!!)

            // when
            val response: ExtractableResponse<Response> = issue(photo.storageKey, token = null)

            // then
            response.statusCode() shouldBe HttpStatus.FORBIDDEN.value()
            response.path<String>("resultCode") shouldBe ResultCode.MISSING_TOKEN_ERROR.code
            shareLinkRepository.count() shouldBe 0L
        }

        @Test
        @DisplayName("storageKey 가 없으면 400 D-01")
        fun givenMissingStorageKey_whenIssue_thenInvalidParameter() {
            issueAndExpect(null, HttpStatus.BAD_REQUEST, ResultCode.INVALID_PARAMETER)
        }

        @Test
        @DisplayName("storageKey 가 공백이면 400 D-01")
        fun givenBlankStorageKey_whenIssue_thenInvalidParameter() {
            issueAndExpect(" ", HttpStatus.BAD_REQUEST, ResultCode.INVALID_PARAMETER)
        }

        private fun issueAndExpect(storageKey: String?, status: HttpStatus, resultCode: ResultCode) {
            val spec: RequestSpecification = RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .contentType(ContentType.JSON)
            val body: Map<String, Any?> = if (storageKey == null) emptyMap() else mapOf("storageKey" to storageKey)
            spec.body(body)
                .`when`()
                .post("/api/media/shares")
                .then()
                .statusCode(status.value())
                .body("resultCode", equalTo(resultCode.code))
        }
    }
}
