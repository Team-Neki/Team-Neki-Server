package com.neki.api.e2e.notification

import com.neki.api.e2e.E2ETestBase
import com.neki.domain.notification.models.Notification
import com.neki.domain.notification.repository.NotificationRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.InvalidDataAccessApiUsageException
import org.springframework.test.context.ActiveProfiles

/**
 * fileName       : NotificationPushAgreedQueryTest
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : 정기 알림 동의자 keyset 조회(findPushAgreedAfter) 검증 (Testcontainers + Flyway)
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT) // 다른 E2E 와 컨텍스트를 공유한다
class NotificationPushAgreedQueryTest : E2ETestBase() {

    @Autowired
    private lateinit var notificationRepository: NotificationRepository

    private fun saveNotification(userId: Long, pushAgreed: Boolean) {
        notificationRepository.save(
            Notification(userId = userId, deviceToken = "token-$userId", pushAgreed = pushAgreed),
        )
    }

    // TB_NOTIFICATION.user_id 는 TB_USER FK 가 없어 유저 행 없이 만든다. 저장 순서를 섞어 정렬을 검증한다
    private fun givenAgreedUsers1357AndDisagreedUser2() {
        saveNotification(5L, true)
        saveNotification(2L, false)
        saveNotification(7L, true)
        saveNotification(1L, true)
        saveNotification(3L, true)
    }

    @Test
    @DisplayName("동의한 유저만 user_id 오름차순으로 돌려준다")
    fun givenAgreedAndDisagreedUsers_whenFindFromZero_thenAgreedUsersInOrder() {
        // given
        givenAgreedUsers1357AndDisagreedUser2()

        // when
        val result: List<Long> = notificationRepository.findPushAgreedAfter(0L, 10).map { it.userId }

        // then
        result shouldBe listOf(1L, 3L, 5L, 7L)
    }

    @Test
    @DisplayName("마지막 user_id 를 다음 커서로 넘기면 겹치거나 빠짐없이 끝까지 순회한다")
    fun givenAgreedUsers_whenPageByLimit2_thenKeysetTraversal() {
        // given
        givenAgreedUsers1357AndDisagreedUser2()

        // when
        val first: List<Long> = notificationRepository.findPushAgreedAfter(0L, 2).map { it.userId }
        val second: List<Long> = notificationRepository.findPushAgreedAfter(first.last(), 2).map { it.userId }
        val third: List<Long> = notificationRepository.findPushAgreedAfter(second.last(), 2).map { it.userId }

        // then
        first shouldBe listOf(1L, 3L)
        second shouldBe listOf(5L, 7L)
        third.shouldBeEmpty()
    }

    @Test
    @DisplayName("동의자가 없으면 빈 리스트다")
    fun givenNoAgreedUser_whenFind_thenEmpty() {
        // given
        saveNotification(2L, false)

        // when
        val result: List<Notification> = notificationRepository.findPushAgreedAfter(0L, 10)

        // then
        result.shouldBeEmpty()
    }

    @Test
    @DisplayName("limit 이 0 이면 거부한다 (IllegalArgumentException 이 InvalidDataAccessApiUsageException 으로 감싸진다)")
    fun givenZeroLimit_whenFind_thenRejected() {
        // when
        // @Repository 예외 변환이 IllegalArgumentException 을 InvalidDataAccessApiUsageException 으로 감싼다
        val exception: InvalidDataAccessApiUsageException = assertThrows<InvalidDataAccessApiUsageException> {
            notificationRepository.findPushAgreedAfter(0L, 0)
        }

        // then
        exception.cause.shouldBeInstanceOf<IllegalArgumentException>()
        exception.cause!!.message shouldBe "limit must be positive: 0"
    }
}
