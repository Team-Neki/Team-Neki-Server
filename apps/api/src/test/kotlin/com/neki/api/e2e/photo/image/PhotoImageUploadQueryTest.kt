package com.neki.api.e2e.photo.image

import com.neki.api.e2e.E2ETestBase
import com.neki.domain.photo.infra.persist.jpa.JpaPhotoImageRepository
import com.neki.domain.photo.models.PhotoImage
import com.neki.domain.photo.repository.PhotoImageRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import java.time.LocalDateTime

/**
 * fileName       : PhotoImageUploadQueryTest
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : 정기 알림 대상 선정용 사진 업로드 조회(기간 내 업로드 유저, 마지막 업로드 시각) 검증 (Testcontainers + Flyway)
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT) // 다른 E2E 와 컨텍스트를 공유한다
class PhotoImageUploadQueryTest : E2ETestBase() {

    @Autowired
    private lateinit var jpaPhotoImageRepository: JpaPhotoImageRepository

    @Autowired
    private lateinit var photoImageRepository: PhotoImageRepository

    private val start: LocalDateTime = LocalDateTime.of(2026, 12, 7, 0, 0)
    private val endExclusive: LocalDateTime = LocalDateTime.of(2026, 12, 14, 0, 0)

    private var nextMediaId: Long = 1L

    /** created_at 은 updatable = false 라 저장 뒤 jdbc 로 고정한다. media_id 는 uk_photo_image_media_id 때문에 행마다 다르게 둔다 */
    private fun savePhoto(userId: Long, createdAt: LocalDateTime, deleted: Boolean = false): Long {
        val photo: PhotoImage = jpaPhotoImageRepository.save(PhotoImage(userId = userId, mediaId = nextMediaId++))
        jdbcTemplate.update(
            "UPDATE TB_PHOTO_IMAGE SET created_at = ?, deleted_at = ? WHERE id = ?",
            createdAt,
            if (deleted) createdAt.plusHours(1) else null,
            photo.id,
        )
        return photo.id!!
    }

    @Test
    @DisplayName("start 는 포함하고 endExclusive 는 제외한다")
    fun givenPhotosAtBoundaries_whenFindUploadedBetween_thenStartInclusiveEndExclusive() {
        // given
        savePhoto(1L, start)
        savePhoto(2L, endExclusive)
        savePhoto(3L, endExclusive.minusNanos(1_000))
        savePhoto(4L, start.minusNanos(1_000))

        // when
        val result: Set<Long> = photoImageRepository.findUserIdsUploadedBetween(
            listOf(1L, 2L, 3L, 4L),
            start,
            endExclusive,
        )

        // then
        result shouldBe setOf(1L, 3L)
    }

    @Test
    @DisplayName("userIds 밖의 유저, 삭제된 사진만 있는 유저는 빼고 여러 장 올린 유저는 한 번만 돌려준다")
    fun givenMixedPhotos_whenFindUploadedBetween_thenFiltered() {
        // given
        savePhoto(1L, start.plusDays(1))
        savePhoto(1L, start.plusDays(2))
        savePhoto(2L, start.plusDays(1), deleted = true)
        savePhoto(3L, start.plusDays(1))

        // when
        val result: Set<Long> = photoImageRepository.findUserIdsUploadedBetween(
            listOf(1L, 2L),
            start,
            endExclusive,
        )

        // then
        result shouldBe setOf(1L)
    }

    @Test
    @DisplayName("기간 내 업로드 조회에 빈 userIds 를 주면 빈 집합이다")
    fun givenEmptyUserIds_whenFindUploadedBetween_thenEmptySet() {
        // given
        savePhoto(1L, start.plusDays(1))

        // when
        val result: Set<Long> = photoImageRepository.findUserIdsUploadedBetween(emptyList(), start, endExclusive)

        // then
        result.shouldBeEmpty()
    }

    @Test
    @DisplayName("구간에 올린 유저만 키로 두고 값은 구간 이후까지 포함한 마지막 업로드 시각이다")
    fun givenPhotos_whenFindLastUploadedAtIfUploadedBetween_thenOnlyUploadersWithLastUpload() {
        // given
        val dayStart: LocalDateTime = LocalDateTime.of(2026, 12, 8, 0, 0)
        val dayEnd: LocalDateTime = LocalDateTime.of(2026, 12, 9, 0, 0)
        val user1Last: LocalDateTime = LocalDateTime.of(2026, 12, 12, 15, 0)
        // 1: 그날 올리고 이후에도 올림 -> 이후 업로드가 마지막
        savePhoto(1L, LocalDateTime.of(2026, 11, 1, 10, 0))
        savePhoto(1L, LocalDateTime.of(2026, 12, 8, 9, 0))
        savePhoto(1L, user1Last)
        // 2: 그날만 올림 -> 그날이 마지막
        savePhoto(2L, LocalDateTime.of(2026, 12, 8, 23, 0))
        // 3: 그날 사진은 삭제됨 -> 키 없음
        savePhoto(3L, LocalDateTime.of(2026, 12, 8, 9, 0), deleted = true)
        savePhoto(3L, LocalDateTime.of(2026, 12, 10, 9, 0))
        // 4: 그날 이후에만 올림 -> 키 없음
        savePhoto(4L, LocalDateTime.of(2026, 12, 10, 9, 0))
        // 5: 경계 -- dayEnd 정각은 구간 밖
        savePhoto(5L, dayEnd)
        // 6: userIds 밖
        savePhoto(6L, LocalDateTime.of(2026, 12, 8, 9, 0))

        // when
        val result: Map<Long, LocalDateTime> = photoImageRepository.findLastUploadedAtIfUploadedBetween(
            listOf(1L, 2L, 3L, 4L, 5L),
            dayStart,
            dayEnd,
        )

        // then
        result shouldBe mapOf(1L to user1Last, 2L to LocalDateTime.of(2026, 12, 8, 23, 0))
    }

    @Test
    @DisplayName("구간 내 마지막 업로드 조회에 빈 userIds 를 주면 빈 맵이다")
    fun givenEmptyUserIds_whenFindLastUploadedAtIfUploadedBetween_thenEmptyMap() {
        // given
        savePhoto(1L, start.plusDays(1))

        // when
        val result: Map<Long, LocalDateTime> =
            photoImageRepository.findLastUploadedAtIfUploadedBetween(emptyList(), start, endExclusive)

        // then
        result.shouldBeEmpty()
    }
}
