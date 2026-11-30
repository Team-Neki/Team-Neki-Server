package com.neki.api.e2e.media.share

import com.neki.api.e2e.E2ETestBase
import com.neki.api.testfixture.aShareLink
import com.neki.domain.media.external.MediaStorage
import com.neki.domain.media.infra.persist.jpa.JpaMediaRepository
import com.neki.domain.media.infra.persist.jpa.JpaShareLinkRepository
import com.neki.domain.media.infra.storage.fake.FakeMediaStorageAdapter
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.models.MediaType
import com.neki.domain.media.models.ShareLink
import com.neki.domain.photo.infra.persist.jpa.JpaPhotoImageRepository
import com.neki.domain.photo.models.PhotoImage
import io.restassured.RestAssured
import io.restassured.http.ContentType
import org.junit.jupiter.api.AfterEach
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * fileName       : ShareE2ETestBase
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : 사진(media) 공유 링크 E2E 테스트 Base class
 * - DB 는 E2ETestBase.truncateAllTables() 가 매 테스트 전에 비운다 (TB_SHARE_LINK 포함)
 */
abstract class ShareE2ETestBase : E2ETestBase() {

    @Autowired
    protected lateinit var photoImageRepository: JpaPhotoImageRepository

    @Autowired
    protected lateinit var mediaRepository: JpaMediaRepository

    @Autowired
    protected lateinit var shareLinkRepository: JpaShareLinkRepository

    @Autowired
    private lateinit var mediaStorage: MediaStorage

    protected val fakeStorage: FakeMediaStorageAdapter
        get() = mediaStorage as FakeMediaStorageAdapter

    @AfterEach
    override fun tearDown() {
        fakeStorage.clearTestData()
        super.tearDown()
    }

    /** photo-booth/<uuid>.jpg 키로 media 를 저장하고, UPLOADED 면 스토리지에 비어 있지 않은 바이트를 넣는다 */
    protected fun createMedia(
        ownerId: Long,
        status: MediaStatus = MediaStatus.UPLOADED,
        storageKey: String = "photo-booth/${UUID.randomUUID()}.jpg",
        mediaType: MediaType = MediaType.PHOTO_BOOTH,
    ): Media {
        val media: Media = mediaRepository.save(
            Media(
                storageKey = storageKey,
                ownerId = ownerId,
                mediaType = mediaType,
                status = status,
                contentType = "image/jpeg",
            ),
        )
        fakeStorage.putTestData(storageKey, imageBytes(storageKey))
        return media
    }

    protected fun createPhoto(userId: Long, mediaId: Long): PhotoImage =
        photoImageRepository.save(PhotoImage(userId = userId, mediaId = mediaId))

    /** 사용자의 UPLOADED 사진 한 장 */
    protected fun createSharablePhoto(userId: Long): Pair<PhotoImage, Media> {
        val media: Media = createMedia(ownerId = userId)
        return createPhoto(userId = userId, mediaId = media.id!!) to media
    }

    /** 사진의 스토리지 키 (앱은 사진 목록·상세 응답의 storageKey 로 공유한다) */
    protected val PhotoImage.storageKey: String
        get() = mediaRepository.findById(mediaId).get().storageKey

    protected fun saveShareLink(
        userId: Long,
        storageKey: String,
        expiresAt: LocalDateTime = LocalDateTime.now().plusDays(7),
        deletedAt: LocalDateTime? = null,
        token: String = randomToken(),
    ): ShareLink = shareLinkRepository.save(
        aShareLink(
            token = token,
            userId = userId,
            storageKey = storageKey,
            expiresAt = expiresAt,
            deletedAt = deletedAt,
        ),
    )

    /** 앱과 같은 경로(DELETE /api/photos)로 사진을 지운다. 사진의 media 도 DELETED 가 된다 */
    protected fun deletePhotoByApi(accessToken: String, photoId: Long) {
        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .contentType(ContentType.JSON)
            .body(mapOf("photoIds" to listOf(photoId)))
            .`when`()
            .delete("/api/photos")
            .then()
            .statusCode(200)
    }

    protected fun imageBytes(storageKey: String): ByteArray = "image-bytes:$storageKey".toByteArray()

    /** 형식은 맞지만 DB 에 없는 토큰 */
    protected fun randomToken(): String = UUID.randomUUID().toString().replace("-", "").padEnd(43, 'x')

    protected fun expectedExpiresAtHeader(expiresAt: LocalDateTime): String =
        expiresAt.atZone(ZoneId.of("Asia/Seoul")).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX"))
}
