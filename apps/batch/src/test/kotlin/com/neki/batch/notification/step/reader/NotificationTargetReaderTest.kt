package com.neki.batch.notification.step.reader

import com.neki.domain.notification.client.PhotoClient
import com.neki.domain.notification.models.MessageVariable
import com.neki.domain.notification.models.Notification
import com.neki.domain.notification.models.SendTarget
import com.neki.domain.notification.repository.NotificationRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * fileName       : NotificationTargetReaderTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 알림 종류별 대상 페이지의 업로드 구간, 필터, 문구 변수, 원시 페이지 메타(scannedCount, lastScannedUserId)를 확인한다
 */
class NotificationTargetReaderTest {

    private lateinit var notificationRepository: NotificationRepository
    private lateinit var photoClient: PhotoClient
    private lateinit var reader: NotificationTargetReader

    // 목요일
    private val businessDate: LocalDate = LocalDate.of(2026, 6, 18)

    @BeforeEach
    fun setUp() {
        notificationRepository = mockk()
        photoClient = mockk()
        reader = NotificationTargetReader(notificationRepository, photoClient)
    }

    private fun agreed(vararg userIds: Long): List<Notification> = userIds.map { id: Long ->
        Notification(userId = id, deviceToken = "token-$id", pushAgreed = true)
    }

    @Test
    @DisplayName("weekend 는 동의자 전원이 대상이고 변수가 없으며 메타는 원시 페이지 기준이다")
    fun givenAgreed_whenWeekendPage_thenAllTargets() {
        // given
        every { notificationRepository.findPushAgreedAfter(0L, 100) } returns agreed(1L, 3L, 4L)

        // when
        val page: SendTargetPage = reader.weekendPage(0L, 100)

        // then
        page.targets shouldContainExactly listOf(
            SendTarget(1L, "token-1"),
            SendTarget(3L, "token-3"),
            SendTarget(4L, "token-4"),
        )
        page.scannedCount shouldBe 3
        page.lastScannedUserId shouldBe 4L
        verify(exactly = 0) { photoClient.findUserIdsUploadedBetween(any(), any(), any()) }
    }

    @Test
    @DisplayName("weekly 는 7일 전 하루 구간을 원시 user_id 전체로 조회하고 통과자만 순서대로 '지난 X요일' 변수를 단다")
    fun givenUploads_whenWeeklyPage_thenFilteredWithLabel() {
        // given
        every { notificationRepository.findPushAgreedAfter(0L, 100) } returns agreed(1L, 3L, 5L)
        every {
            photoClient.findUserIdsUploadedBetween(
                listOf(1L, 3L, 5L),
                LocalDateTime.of(2026, 6, 11, 0, 0),
                LocalDateTime.of(2026, 6, 12, 0, 0),
            )
        } returns setOf(5L, 1L)
        every { photoClient.findLastUploadedAt(setOf(5L, 1L)) } returns mapOf(
            1L to LocalDateTime.of(2026, 6, 17, 9, 0),
            5L to LocalDateTime.of(2026, 6, 11, 10, 0),
        )

        // when
        val page: SendTargetPage = reader.weeklyPage(businessDate, 0L, 100)

        // then
        page.targets.map { target: SendTarget -> target.userId } shouldContainExactly listOf(1L, 5L)
        page.targets[0].variables shouldBe mapOf(MessageVariable.RECENT_UPLOAD_DAY to "지난 수요일")
        page.targets[1].variables shouldBe mapOf(MessageVariable.RECENT_UPLOAD_DAY to "지난 목요일")
        page.scannedCount shouldBe 3
        page.lastScannedUserId shouldBe 5L
    }

    @Test
    @DisplayName("weekly 에서 전부 걸러지면 targets 는 비고 메타는 원시 페이지 기준이며 마지막 업로드는 조회하지 않는다")
    fun givenNoUploads_whenWeeklyPage_thenEmptyTargetsWithRawMeta() {
        // given
        every { notificationRepository.findPushAgreedAfter(0L, 100) } returns agreed(1L, 2L)
        every { photoClient.findUserIdsUploadedBetween(any(), any(), any()) } returns emptySet()

        // when
        val page: SendTargetPage = reader.weeklyPage(businessDate, 0L, 100)

        // then
        page.targets.shouldBeEmpty()
        page.scannedCount shouldBe 2
        page.lastScannedUserId shouldBe 2L
        verify(exactly = 0) { photoClient.findLastUploadedAt(any()) }
    }

    @Test
    @DisplayName("weekly 에서 마지막 업로드가 없으면 변수값은 null 이다")
    fun givenNoLastUpload_whenWeeklyPage_thenNullVariable() {
        // given
        every { notificationRepository.findPushAgreedAfter(0L, 100) } returns agreed(1L)
        every { photoClient.findUserIdsUploadedBetween(any(), any(), any()) } returns setOf(1L)
        every { photoClient.findLastUploadedAt(any()) } returns emptyMap()

        // when
        val page: SendTargetPage = reader.weeklyPage(businessDate, 0L, 100)

        // then
        page.targets.single().variables shouldBe mapOf(MessageVariable.RECENT_UPLOAD_DAY to null)
    }

    @Test
    @DisplayName("holiday 는 [1개월 전 00:00, 다음 날 00:00) 구간 업로드 동의자에게 공휴일명 변수를 단다")
    fun givenUploads_whenHolidayPage_thenFilteredWithHolidayName() {
        // given
        every { notificationRepository.findPushAgreedAfter(10L, 100) } returns agreed(11L, 12L, 13L)
        every {
            photoClient.findUserIdsUploadedBetween(
                listOf(11L, 12L, 13L),
                LocalDateTime.of(2026, 5, 18, 0, 0),
                LocalDateTime.of(2026, 6, 19, 0, 0),
            )
        } returns setOf(13L, 11L)

        // when
        val page: SendTargetPage = reader.holidayPage(businessDate, "테스트공휴일", 10L, 100)

        // then
        page.targets shouldContainExactly listOf(
            SendTarget(11L, "token-11", mapOf(MessageVariable.HOLIDAY_NAME to "테스트공휴일")),
            SendTarget(13L, "token-13", mapOf(MessageVariable.HOLIDAY_NAME to "테스트공휴일")),
        )
        page.scannedCount shouldBe 3
        page.lastScannedUserId shouldBe 13L
    }

    @Test
    @DisplayName("원시 페이지가 비면 PhotoClient 를 부르지 않고 빈 페이지다")
    fun givenNoAgreed_whenPages_thenNoPhotoClientCall() {
        // given
        every { notificationRepository.findPushAgreedAfter(any(), any()) } returns emptyList()

        // when
        val pages: List<SendTargetPage> = listOf(
            reader.weeklyPage(businessDate, 0L, 100),
            reader.holidayPage(businessDate, "테스트공휴일", 0L, 100),
            reader.weekendPage(0L, 100),
        )

        // then
        pages.forEach { page: SendTargetPage -> page shouldBe SendTargetPage(emptyList(), 0, null) }
        verify(exactly = 0) { photoClient.findUserIdsUploadedBetween(any(), any(), any()) }
        verify(exactly = 0) { photoClient.findLastUploadedAt(any()) }
    }
}
