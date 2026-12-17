package com.neki.api.e2e.media.share

import com.neki.core.code.ResultCode
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.ShareLink
import com.neki.domain.photo.infra.persist.jpa.JpaFolderRepository
import com.neki.domain.photo.models.Folder
import com.neki.domain.photo.models.PhotoImage
import com.neki.domain.photo.models.UploadMethod
import com.neki.domain.user.models.User
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.restassured.RestAssured
import io.restassured.http.ContentType
import io.restassured.response.ExtractableResponse
import io.restassured.response.Response
import io.restassured.specification.RequestSpecification
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * fileName       : SaveSharedPhotoE2ETest
 * author         : darren
 * date           : 2026. 12. 5.
 * description    : POST /api/photos/shared E2E 테스트 (공유받은 사진을 받은 사람 앨범에 저장)
 * - 받은 사람 소유 TB_MEDIA 행은 원본과 같은 storage_key 를 가리킨다 (S3 재업로드 없음)
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SaveSharedPhotoE2ETest : ShareE2ETestBase() {

    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var folderRepository: JpaFolderRepository

    private lateinit var sharer: User
    private lateinit var sharerToken: String
    private lateinit var receiver: User
    private lateinit var receiverToken: String

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"

        val (sharerUser, sharerAccessToken) = createTestUserAndToken(email = "sharer@example.com")
        sharer = sharerUser
        sharerToken = sharerAccessToken
        val (receiverUser, receiverAccessToken) = createTestUserAndToken(email = "receiver@example.com")
        receiver = receiverUser
        receiverToken = receiverAccessToken
    }

    private fun save(
        token: String?,
        folderId: Long? = null,
        accessToken: String? = receiverToken,
    ): ExtractableResponse<Response> {
        val spec: RequestSpecification = RestAssured.given().contentType(ContentType.JSON)
        if (accessToken != null) spec.header("Authorization", "Bearer $accessToken")
        val body: Map<String, Any?> = mapOf("token" to token, "folderId" to folderId)
        return spec.body(body).`when`().post("/api/photos/shared").then().extract()
    }

    private fun listPhotos(accessToken: String, folderId: Long? = null): ExtractableResponse<Response> {
        val spec: RequestSpecification = RestAssured.given().header("Authorization", "Bearer $accessToken")
        if (folderId != null) spec.queryParam("folderId", folderId)
        return spec.`when`().get("/api/photos").then().statusCode(200).extract()
    }

    /** 공유자 사진 한 장(원본 메타데이터 포함)과 그 사진의 살아 있는 링크 */
    private fun sharedPhoto(mediaType: MediaType = MediaType.PHOTO_BOOTH): Triple<PhotoImage, Media, ShareLink> {
        val storageKey = "${mediaType.prefix}/${UUID.randomUUID()}.jpg"
        val media: Media = mediaRepository.save(
            Media(
                storageKey = storageKey,
                ownerId = sharer.id!!,
                mediaType = mediaType,
                status = MediaStatus.UPLOADED,
                contentType = "image/jpeg",
                width = 1080,
                height = 1440,
                size = 123_456L,
            ),
        )
        fakeStorage.putTestData(storageKey, imageBytes(storageKey))
        val photo: PhotoImage = createPhoto(userId = sharer.id!!, mediaId = media.id!!)
        val link: ShareLink = saveShareLink(sharer.id!!, storageKey)
        return Triple(photo, media, link)
    }

    private fun mediasOf(ownerId: Long): List<Media> = mediaRepository.findAll().filter { it.ownerId == ownerId }

    private fun uploadedMediasOf(ownerId: Long): List<Media> =
        mediasOf(ownerId).filter { it.status == MediaStatus.UPLOADED }

    /** soft delete 된 사진은 @SQLRestriction 으로 빠진다 */
    private fun photosOf(userId: Long): List<PhotoImage> = photoImageRepository.findAll().filter { it.userId == userId }

    private fun withdraw(user: User) {
        user.withdraw()
        userRepository.save(user)
    }

    private fun ExtractableResponse<Response>.shouldFailWith(status: HttpStatus, resultCode: ResultCode) {
        statusCode() shouldBe status.value()
        path<String>("resultCode") shouldBe resultCode.code
    }

    @Nested
    @DisplayName("200")
    inner class SuccessTests {

        @Test
        @DisplayName("저장하면 같은 storage_key 를 가리키는 받은 사람 소유 media 와 SHARE 사진이 생기고, 응답 data 는 없다")
        fun givenValidLink_whenSave_thenCreatesReceiverMediaAndSharePhoto() {
            // given
            val (_, source, link) = sharedPhoto()

            // when
            val response: ExtractableResponse<Response> = save(link.token)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            response.path<String>("resultCode") shouldBe ResultCode.SUCCESS.code
            response.path<Any?>("data") shouldBe null

            val copies: List<Media> = mediasOf(receiver.id!!)
            copies shouldHaveSize 1
            val copy: Media = copies.single()
            copy.storageKey shouldBe source.storageKey
            copy.status shouldBe MediaStatus.UPLOADED
            copy.mediaType shouldBe source.mediaType
            copy.contentType shouldBe source.contentType
            copy.width shouldBe source.width
            copy.height shouldBe source.height
            copy.size shouldBe source.size
            copy.adminManaged shouldBe false

            val photos: List<PhotoImage> = photosOf(receiver.id!!)
            photos shouldHaveSize 1
            photos.single().mediaId shouldBe copy.id
            photos.single().uploadMethod shouldBe UploadMethod.SHARE

            val list: ExtractableResponse<Response> = listPhotos(receiverToken)
            list.path<List<String>>("data.items.storageKey") shouldContainExactlyInAnyOrder listOf(source.storageKey)

            // 공유자의 원본은 그대로다
            mediaRepository.findById(source.id!!).get().status shouldBe MediaStatus.UPLOADED
        }

        @Test
        @DisplayName("folderId 를 주면 그 폴더 사진 목록에 나온다")
        fun givenFolder_whenSave_thenPhotoIsInFolder() {
            // given
            val (_, source, link) = sharedPhoto()
            val folder: Folder = folderRepository.save(Folder(userId = receiver.id!!, name = "받은 사진"))

            // when
            val response: ExtractableResponse<Response> = save(link.token, folderId = folder.id)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            val list: ExtractableResponse<Response> = listPhotos(receiverToken, folderId = folder.id)
            list.path<List<String>>("data.items.storageKey") shouldContainExactlyInAnyOrder listOf(source.storageKey)
        }

        @Test
        @DisplayName("같은 사람이 두 번 저장해도 둘 다 200 이고 UPLOADED media 1개, 사진 1개다")
        fun givenSavedTwice_whenSave_thenIdempotent() {
            // given
            val (_, _, link) = sharedPhoto()

            // when
            val first: ExtractableResponse<Response> = save(link.token)
            val second: ExtractableResponse<Response> = save(link.token)

            // then
            first.statusCode() shouldBe HttpStatus.OK.value()
            second.statusCode() shouldBe HttpStatus.OK.value()
            uploadedMediasOf(receiver.id!!) shouldHaveSize 1
            photosOf(receiver.id!!) shouldHaveSize 1
        }

        @Test
        @DisplayName("받은 사람에게 같은 key 의 INITIATED 행이 있어도 200 이고 새 UPLOADED 행과 사진이 생기며 INITIATED 행은 남는다")
        fun givenInitiatedRowWithSameKey_whenSave_thenNewUploadedCopy() {
            // given
            val (_, source, link) = sharedPhoto()
            val initiated: Media =
                createMedia(ownerId = receiver.id!!, storageKey = source.storageKey, status = MediaStatus.INITIATED)

            // when
            val response: ExtractableResponse<Response> = save(link.token)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            val medias: List<Media> = mediasOf(receiver.id!!)
            medias shouldHaveSize 2
            mediaRepository.findById(initiated.id!!).get().status shouldBe MediaStatus.INITIATED
            val copy: Media = medias.single { it.status == MediaStatus.UPLOADED }
            copy.storageKey shouldBe source.storageKey
            val photos: List<PhotoImage> = photosOf(receiver.id!!)
            photos shouldHaveSize 1
            photos.single().mediaId shouldBe copy.id
        }

        @Test
        @DisplayName("공유자가 자기 링크를 저장하면 새 행 없이 원본 사진 그대로 200")
        fun givenSharerSavesOwnLink_whenSave_thenNoOp() {
            // given
            val (photo, source, link) = sharedPhoto()

            // when
            val response: ExtractableResponse<Response> = save(link.token, accessToken = sharerToken)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            mediaRepository.findAll().map { it.id } shouldContainExactlyInAnyOrder listOf(source.id)
            photoImageRepository.findAll().map { it.id } shouldContainExactlyInAnyOrder listOf(photo.id)
        }

        @Test
        @DisplayName("받은 사람이 지운 뒤 다시 저장하면 DELETED 1개 + UPLOADED 1개가 되고 새 사진이 나온다")
        fun givenReceiverDeleted_whenSaveAgain_thenNewCopy() {
            // given
            val (_, source, link) = sharedPhoto()
            save(link.token).statusCode() shouldBe HttpStatus.OK.value()
            val firstPhoto: PhotoImage = photosOf(receiver.id!!).single()
            deletePhotoByApi(receiverToken, firstPhoto.id!!)

            // when
            val response: ExtractableResponse<Response> = save(link.token)

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            mediasOf(receiver.id!!).map { it.status } shouldContainExactlyInAnyOrder
                listOf(MediaStatus.DELETED, MediaStatus.UPLOADED)
            val photos: List<PhotoImage> = photosOf(receiver.id!!)
            photos shouldHaveSize 1
            (photos.single().id == firstPhoto.id) shouldBe false
            val list: ExtractableResponse<Response> = listPhotos(receiverToken)
            list.path<List<String>>("data.items.storageKey") shouldContainExactlyInAnyOrder listOf(source.storageKey)
        }

        @Test
        @DisplayName("저장한 뒤 공유자가 사진을 지워도 받은 사람의 사진 상세는 200")
        fun givenSharerDeletedAfterSave_whenGetReceiverPhoto_thenOk() {
            // given
            val (sharerPhoto, source, link) = sharedPhoto()
            save(link.token).statusCode() shouldBe HttpStatus.OK.value()
            val receiverPhoto: PhotoImage = photosOf(receiver.id!!).single()

            // when
            deletePhotoByApi(sharerToken, sharerPhoto.id!!)

            // then
            mediaRepository.findById(source.id!!).get().status shouldBe MediaStatus.DELETED
            val detail: ExtractableResponse<Response> = RestAssured.given()
                .header("Authorization", "Bearer $receiverToken")
                .`when`()
                .get("/api/photos/${receiverPhoto.id}")
                .then()
                .extract()
            detail.statusCode() shouldBe HttpStatus.OK.value()
            detail.path<String>("data.storageKey") shouldBe source.storageKey
        }

        @Test
        @DisplayName("받은 사람이 저장한 사진을 지워도 공유자 링크 조회는 200")
        fun givenReceiverDeleted_whenViewSharerLink_thenOk() {
            // given
            val (_, _, link) = sharedPhoto()
            save(link.token).statusCode() shouldBe HttpStatus.OK.value()
            deletePhotoByApi(receiverToken, photosOf(receiver.id!!).single().id!!)

            // when
            val response: ExtractableResponse<Response> =
                RestAssured.given().`when`().get("/api/media/shares/${link.token}").then().extract()

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
        }

        @Test
        @DisplayName("받은 사람은 저장한 사진의 storageKey 로 다시 공유 링크를 발급할 수 있다")
        fun givenSavedPhoto_whenReceiverIssuesLink_thenOk() {
            // given
            val (_, source, link) = sharedPhoto()
            save(link.token).statusCode() shouldBe HttpStatus.OK.value()

            // when
            val response: ExtractableResponse<Response> = RestAssured.given()
                .header("Authorization", "Bearer $receiverToken")
                .contentType(ContentType.JSON)
                .body(mapOf("storageKey" to source.storageKey))
                .`when`()
                .post("/api/media/shares")
                .then()
                .extract()

            // then
            response.statusCode() shouldBe HttpStatus.OK.value()
            shareLinkRepository.findAll().filter { it.userId == receiver.id } shouldHaveSize 1
        }

        /**
         * copyForReceiver 를 트랜잭션 안에서 호출하면 깨지는 회귀를 확률적으로 탐지한다.
         * 두 요청의 시작만 맞추므로 unique 위반 경로를 반드시 타지는 않는다. 확정 검증은 ShareServiceTest 의 위반 후 재조회 케이스가 맡는다.
         * unique 위반이 난 INSERT 가 바깥 트랜잭션을 aborted 로 만들면 재조회가 실패해 한쪽이 500/409 가 된다.
         */
        @Test
        @DisplayName("같은 사람이 동시에 두 번 저장해도 둘 다 200 이고 UPLOADED media 1개, 사진 1개다")
        fun givenConcurrentSaves_whenSave_thenBothOkAndSingleRows() {
            // given
            val (_, _, link) = sharedPhoto()
            val threads = 2
            val ready = CountDownLatch(threads)
            val start = CountDownLatch(1)
            val executor: ExecutorService = Executors.newFixedThreadPool(threads)

            // when
            val futures: List<Future<Int>> = (1..threads).map {
                executor.submit<Int> {
                    ready.countDown()
                    start.await()
                    save(link.token).statusCode()
                }
            }
            ready.await(5, TimeUnit.SECONDS) shouldBe true
            start.countDown()
            val statuses: List<Int> = futures.map { it.get(30, TimeUnit.SECONDS) }
            executor.shutdown()

            // then
            statuses shouldContainExactlyInAnyOrder listOf(HttpStatus.OK.value(), HttpStatus.OK.value())
            uploadedMediasOf(receiver.id!!) shouldHaveSize 1
            photosOf(receiver.id!!) shouldHaveSize 1
        }
    }

    @Nested
    @DisplayName("400")
    inner class BadRequestTests {

        @Test
        @DisplayName("token 이 비어 있으면 400 D-01")
        fun givenBlankToken_whenSave_thenInvalidParameter() {
            // when
            val response: ExtractableResponse<Response> = save(" ")

            // then
            response.shouldFailWith(HttpStatus.BAD_REQUEST, ResultCode.INVALID_PARAMETER)
        }

        @Test
        @DisplayName("token 이 없으면 400 D-01")
        fun givenMissingToken_whenSave_thenInvalidParameter() {
            // when
            val response: ExtractableResponse<Response> = save(null)

            // then
            response.shouldFailWith(HttpStatus.BAD_REQUEST, ResultCode.INVALID_PARAMETER)
        }

        @Test
        @DisplayName("남의 폴더를 주면 400 D-04 이고 받은 사람 media 를 만들지 않는다")
        fun givenOthersFolder_whenSave_thenNotFoundAndNoMedia() {
            // given
            val (_, _, link) = sharedPhoto()
            val othersFolder: Folder = folderRepository.save(Folder(userId = sharer.id!!, name = "공유자 폴더"))

            // when
            val response: ExtractableResponse<Response> = save(link.token, folderId = othersFolder.id)

            // then
            response.shouldFailWith(HttpStatus.BAD_REQUEST, ResultCode.NOT_FOUND)
            mediasOf(receiver.id!!) shouldHaveSize 0
            photosOf(receiver.id!!) shouldHaveSize 0
        }
    }

    @Nested
    @DisplayName("404")
    inner class NotFoundTests {

        @Test
        @DisplayName("형식이 틀린 토큰은 404 D-19")
        fun givenMalformedToken_whenSave_thenShareNotFound() {
            // when
            val response: ExtractableResponse<Response> = save("abc")

            // then
            response.shouldFailWith(HttpStatus.NOT_FOUND, ResultCode.SHARE_NOT_FOUND)
            mediasOf(receiver.id!!) shouldHaveSize 0
        }

        @Test
        @DisplayName("형식은 맞지만 없는 토큰은 404 D-19")
        fun givenUnknownToken_whenSave_thenShareNotFound() {
            // when
            val response: ExtractableResponse<Response> = save(randomToken())

            // then
            response.shouldFailWith(HttpStatus.NOT_FOUND, ResultCode.SHARE_NOT_FOUND)
            mediasOf(receiver.id!!) shouldHaveSize 0
        }
    }

    @Nested
    @DisplayName("410")
    inner class GoneTests {

        @Test
        @DisplayName("만료된 링크는 410 D-20")
        fun givenExpiredLink_whenSave_thenGone() {
            // given
            val (photo, _, _) = sharedPhoto()
            val expired: ShareLink =
                saveShareLink(sharer.id!!, photo.storageKey, expiresAt = LocalDateTime.now().minusSeconds(1))

            // when
            val response: ExtractableResponse<Response> = save(expired.token)

            // then
            response.shouldFailWith(HttpStatus.GONE, ResultCode.SHARE_EXPIRED)
            mediasOf(receiver.id!!) shouldHaveSize 0
        }

        @Test
        @DisplayName("공유자가 탈퇴했으면 410 D-20")
        fun givenWithdrawnSharer_whenSave_thenGone() {
            // given
            val (_, _, link) = sharedPhoto()
            withdraw(sharer)

            // when
            val response: ExtractableResponse<Response> = save(link.token)

            // then
            response.shouldFailWith(HttpStatus.GONE, ResultCode.SHARE_EXPIRED)
            mediasOf(receiver.id!!) shouldHaveSize 0
        }

        @Test
        @DisplayName("공유자가 사진을 지웠으면 410 D-20")
        fun givenSharerDeletedPhoto_whenSave_thenGone() {
            // given
            val (photo, _, link) = sharedPhoto()
            deletePhotoByApi(sharerToken, photo.id!!)

            // when
            val response: ExtractableResponse<Response> = save(link.token)

            // then
            response.shouldFailWith(HttpStatus.GONE, ResultCode.SHARE_EXPIRED)
            mediasOf(receiver.id!!) shouldHaveSize 0
        }

        @Test
        @DisplayName("원본이 인생네컷(PHOTO_BOOTH)이 아니면 410 D-20")
        fun givenNonPhotoBoothSource_whenSave_thenGone() {
            // given
            val (_, _, link) = sharedPhoto(mediaType = MediaType.ATTACHMENT)

            // when
            val response: ExtractableResponse<Response> = save(link.token)

            // then
            response.shouldFailWith(HttpStatus.GONE, ResultCode.SHARE_EXPIRED)
            mediasOf(receiver.id!!) shouldHaveSize 0
        }
    }

    @Nested
    @DisplayName("403")
    inner class ForbiddenTests {

        @Test
        @DisplayName("인증이 없으면 403 D-996")
        fun givenNoAuth_whenSave_thenForbidden() {
            // given
            val (_, _, link) = sharedPhoto()

            // when
            val response: ExtractableResponse<Response> = save(link.token, accessToken = null)

            // then
            response.shouldFailWith(HttpStatus.FORBIDDEN, ResultCode.MISSING_TOKEN_ERROR)
            mediasOf(receiver.id!!) shouldHaveSize 0
        }
    }
}
