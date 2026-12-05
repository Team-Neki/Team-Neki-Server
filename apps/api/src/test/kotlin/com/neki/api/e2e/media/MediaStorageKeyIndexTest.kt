package com.neki.api.e2e.media

import com.neki.api.e2e.E2ETestBase
import com.neki.domain.media.infra.persist.jpa.JpaMediaRepository
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.models.MediaType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.ActiveProfiles
import java.util.UUID

/**
 * fileName       : MediaStorageKeyIndexTest
 * author         : darren
 * date           : 2026. 12. 5.
 * description    : V54 uk_media_storage_key_owner_uploaded (storage_key, owner_id) WHERE status = 'UPLOADED' 검증 (Testcontainers + Flyway)
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT) // 다른 E2E 와 컨텍스트를 공유한다
class MediaStorageKeyIndexTest : E2ETestBase() {

    @Autowired
    private lateinit var mediaRepository: JpaMediaRepository

    private val ownerId: Long = 1L
    private val otherOwnerId: Long = 2L

    private fun media(ownerId: Long, storageKey: String, status: MediaStatus): Media = Media(
        storageKey = storageKey,
        ownerId = ownerId,
        mediaType = MediaType.PHOTO_BOOTH,
        status = status,
        contentType = "image/jpeg",
    )

    private fun newKey(): String = "photo-booth/${UUID.randomUUID()}.jpg"

    @Test
    @DisplayName("같은 (storage_key, owner) 에 UPLOADED 행 두 개는 unique 위반이다")
    fun givenTwoUploadedRows_whenSave_thenViolation() {
        // given
        val key: String = newKey()
        mediaRepository.save(media(ownerId, key, MediaStatus.UPLOADED))

        // when & then
        assertThrows<DataIntegrityViolationException> {
            mediaRepository.save(media(ownerId, key, MediaStatus.UPLOADED))
        }
    }

    @Test
    @DisplayName("같은 (storage_key, owner) 에 UPLOADED 와 INITIATED 행은 허용한다")
    fun givenUploadedAndInitiated_whenSave_thenAllowed() {
        // given
        val key: String = newKey()
        mediaRepository.save(media(ownerId, key, MediaStatus.UPLOADED))

        // when
        mediaRepository.save(media(ownerId, key, MediaStatus.INITIATED))

        // then
        mediaRepository.findAllByStorageKeyIn(listOf(key)).size shouldBe 2
    }

    @Test
    @DisplayName("둘 중 하나가 DELETED 면 같은 (storage_key, owner) 를 허용한다")
    fun givenOneDeleted_whenSave_thenAllowed() {
        // given
        val key: String = newKey()
        mediaRepository.save(media(ownerId, key, MediaStatus.DELETED))

        // when
        mediaRepository.save(media(ownerId, key, MediaStatus.UPLOADED))
        mediaRepository.save(media(ownerId, key, MediaStatus.DELETED))

        // then
        mediaRepository.findAllByStorageKeyIn(listOf(key)).size shouldBe 3
    }

    @Test
    @DisplayName("소유자가 다르면 같은 storage_key 의 UPLOADED 행을 허용한다")
    fun givenDifferentOwners_whenSave_thenAllowed() {
        // given
        val key: String = newKey()
        mediaRepository.save(media(ownerId, key, MediaStatus.UPLOADED))

        // when
        mediaRepository.save(media(otherOwnerId, key, MediaStatus.UPLOADED))

        // then
        mediaRepository.findAllByStorageKeyIn(listOf(key)).size shouldBe 2
    }
}
