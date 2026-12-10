package com.neki.batch.notification.application

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.notification.external.PushNotificationSender
import com.neki.domain.notification.models.MessageTone
import com.neki.domain.notification.models.NotificationHist
import com.neki.domain.notification.models.NotificationLog
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.PreparedNotification
import com.neki.domain.notification.models.PushSendStatus
import com.neki.domain.notification.models.RenderedMessage
import com.neki.domain.notification.models.SendTarget
import com.neki.domain.notification.repository.NotificationHistRepository
import com.neki.domain.notification.repository.NotificationLogRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotBeBlank
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import java.time.Instant
import java.time.LocalDate

/**
 * fileName       : NotificationSendServiceTest
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : NotificationSendService 의 분기 단위 테스트. 발송 결과별 notification_log 적재,
 *                  성공 건만 runNew 안에서 hist 적재, 예외 전파/흡수 범위, prepare 의 중복 판정을 검증한다.
 *                  실제 트랜잭션 격리는 NotificationHistBestEffortTest 가 다룬다
 */
class NotificationSendServiceTest {

    private lateinit var notificationLogRepository: NotificationLogRepository
    private lateinit var notificationHistRepository: NotificationHistRepository
    private lateinit var pushNotificationSender: PushNotificationSender
    private lateinit var transactionRunner: TransactionRunner
    private lateinit var service: NotificationSendService

    // runNew 람다가 실행 중인지 표시한다. hist save 가 새 트랜잭션 안에서 불렸는지 확인하는 데 쓴다
    private var inNewTx: Boolean = false

    private val businessDate: LocalDate = LocalDate.of(2026, 9, 22)
    private val target: SendTarget = SendTarget(userId = 7L, fcmToken = "token-7")
    private val prepared: PreparedNotification = PreparedNotification(
        target = target,
        type = NotificationType.WEEKEND_EXPLORE,
        message = RenderedMessage(
            title = "주말 전 포토부스 확인하기",
            body = "본문",
            actualTone = MessageTone.INFORMATIVE,
            variableApplied = false,
        ),
        businessDate = businessDate,
    )

    @BeforeEach
    fun setUp() {
        notificationLogRepository = mockk()
        notificationHistRepository = mockk()
        pushNotificationSender = mockk()
        transactionRunner = mockk()
        inNewTx = false
        // runNew 는 플래그를 켠 채 전달받은 람다를 실행한다
        every { transactionRunner.runNew<Any?>(any()) } answers {
            inNewTx = true
            try {
                firstArg<() -> Any?>().invoke()
            } finally {
                inNewTx = false
            }
        }
        every { notificationLogRepository.save(any()) } answers { firstArg() }
        service = NotificationSendService(
            notificationLogRepository = notificationLogRepository,
            notificationHistRepository = notificationHistRepository,
            pushNotificationSender = pushNotificationSender,
            transactionRunner = transactionRunner,
        )
    }

    @Test
    @DisplayName("발송 성공이면 log 를 SUCCESS 로 남기고 hist 를 runNew 안에서 적재한다")
    fun dispatchSuccess() {
        // given
        every { pushNotificationSender.send("token-7", prepared.message.title, prepared.message.body, null) } returns
            "message-id"
        val savedLog = slot<NotificationLog>()
        every { notificationLogRepository.save(capture(savedLog)) } answers { savedLog.captured }
        val savedHist = slot<NotificationHist>()
        var histSavedInNewTx = false
        every { notificationHistRepository.save(capture(savedHist)) } answers {
            histSavedInNewTx = inNewTx
            savedHist.captured
        }

        // when
        val before: Instant = Instant.now()
        val status: PushSendStatus = service.dispatch(prepared)
        val after: Instant = Instant.now()

        // then
        status shouldBe PushSendStatus.SUCCESS
        savedLog.captured.userId shouldBe 7L
        savedLog.captured.notificationType shouldBe NotificationType.WEEKEND_EXPLORE
        savedLog.captured.businessDate shouldBe businessDate
        savedLog.captured.sendStatus shouldBe PushSendStatus.SUCCESS
        savedLog.captured.title shouldBe prepared.message.title
        (savedLog.captured.sentAt >= before && savedLog.captured.sentAt <= after) shouldBe true
        histSavedInNewTx shouldBe true
        savedHist.captured.userId shouldBe 7L
        savedHist.captured.type shouldBe "WEEKEND_EXPLORE"
        savedHist.captured.title shouldBe prepared.message.title
        savedHist.captured.body shouldBe prepared.message.body
        savedHist.captured.link.shouldBeNull()
        verify(exactly = 1) { transactionRunner.runNew<Any?>(any()) }
    }

    @Test
    @DisplayName("PUSH_SEND_FAILED 면 log 를 FAILED 로 남기고 hist 는 적재하지 않는다")
    fun dispatchPushSendFailed() {
        // given
        every { pushNotificationSender.send(any(), any(), any(), any()) } throws
            BusinessException(ResultCode.PUSH_SEND_FAILED)
        val savedLog = slot<NotificationLog>()
        every { notificationLogRepository.save(capture(savedLog)) } answers { savedLog.captured }

        // when
        val status: PushSendStatus = service.dispatch(prepared)

        // then
        status shouldBe PushSendStatus.FAILED
        savedLog.captured.sendStatus shouldBe PushSendStatus.FAILED
        verify(exactly = 0) { transactionRunner.runNew<Any?>(any()) }
        verify(exactly = 0) { notificationHistRepository.save(any()) }
    }

    @Test
    @DisplayName("그 밖의 Exception 도 FAILED 로 흡수하고 hist 는 적재하지 않는다")
    fun dispatchUnexpectedException() {
        // given
        every { pushNotificationSender.send(any(), any(), any(), any()) } throws IllegalArgumentException("bad token")
        val savedLog = slot<NotificationLog>()
        every { notificationLogRepository.save(capture(savedLog)) } answers { savedLog.captured }

        // when
        val status: PushSendStatus = service.dispatch(prepared)

        // then
        status shouldBe PushSendStatus.FAILED
        savedLog.captured.sendStatus shouldBe PushSendStatus.FAILED
        verify(exactly = 0) { transactionRunner.runNew<Any?>(any()) }
        verify(exactly = 0) { notificationHistRepository.save(any()) }
    }

    @Test
    @DisplayName("PUSH_NOT_CONFIGURED 는 전파하고 log 와 hist 를 남기지 않는다")
    fun dispatchPushNotConfigured() {
        // given
        every { pushNotificationSender.send(any(), any(), any(), any()) } throws
            BusinessException(ResultCode.PUSH_NOT_CONFIGURED)

        // when
        val thrown: BusinessException = shouldThrow<BusinessException> { service.dispatch(prepared) }

        // then
        thrown.resultCode shouldBe ResultCode.PUSH_NOT_CONFIGURED
        verify(exactly = 0) { notificationLogRepository.save(any()) }
        verify(exactly = 0) { transactionRunner.runNew<Any?>(any()) }
        verify(exactly = 0) { notificationHistRepository.save(any()) }
    }

    @Test
    @DisplayName("hist 저장이 실패해도 SUCCESS 를 반환하고 log 는 저장된다")
    fun dispatchHistSaveFailure() {
        // given
        every { pushNotificationSender.send(any(), any(), any(), any()) } returns "message-id"
        every { notificationHistRepository.save(any()) } throws DataIntegrityViolationException("too long")

        // when
        val status: PushSendStatus = service.dispatch(prepared)

        // then
        status shouldBe PushSendStatus.SUCCESS
        verify(exactly = 1) { notificationLogRepository.save(match { it.sendStatus == PushSendStatus.SUCCESS }) }
        verify(exactly = 1) { notificationHistRepository.save(any()) }
    }

    @Test
    @DisplayName("runNew 자체가 실패해도 흡수하고 SUCCESS 를 반환한다")
    fun dispatchRunNewFailure() {
        // given
        every { pushNotificationSender.send(any(), any(), any(), any()) } returns "message-id"
        every { transactionRunner.runNew<Any?>(any()) } throws IllegalStateException("cannot open transaction")

        // when
        val status: PushSendStatus = service.dispatch(prepared)

        // then
        status shouldBe PushSendStatus.SUCCESS
        verify(exactly = 1) { notificationLogRepository.save(any()) }
        verify(exactly = 0) { notificationHistRepository.save(any()) }
    }

    @Test
    @DisplayName("runNew 가 람다를 실행하지 않으면 hist save 는 호출되지 않는다")
    fun dispatchHistOnlyInsideRunNew() {
        // given
        every { pushNotificationSender.send(any(), any(), any(), any()) } returns "message-id"
        every { transactionRunner.runNew<Any?>(any()) } returns null

        // when
        val status: PushSendStatus = service.dispatch(prepared)

        // then
        status shouldBe PushSendStatus.SUCCESS
        verify(exactly = 1) { transactionRunner.runNew<Any?>(any()) }
        verify(exactly = 0) { notificationHistRepository.save(any()) }
    }

    @Test
    @DisplayName("log 저장 실패는 전파하고 hist 는 적재하지 않는다")
    fun dispatchLogSaveFailure() {
        // given
        every { pushNotificationSender.send(any(), any(), any(), any()) } returns "message-id"
        every { notificationLogRepository.save(any()) } throws DataIntegrityViolationException("duplicate key")

        // when, then
        shouldThrow<DataIntegrityViolationException> { service.dispatch(prepared) }
        verify(exactly = 0) { transactionRunner.runNew<Any?>(any()) }
        verify(exactly = 0) { notificationHistRepository.save(any()) }
    }

    @Test
    @DisplayName("발송 중 Error 는 흡수하지 않고 전파한다")
    fun dispatchErrorPropagates() {
        // given
        every { pushNotificationSender.send(any(), any(), any(), any()) } throws OutOfMemoryError("test")

        // when, then
        shouldThrow<OutOfMemoryError> { service.dispatch(prepared) }
        verify(exactly = 0) { notificationLogRepository.save(any()) }
        verify(exactly = 0) { notificationHistRepository.save(any()) }
    }

    @Test
    @DisplayName("이미 이력이 있으면 prepare 는 null 이고 발송과 log 저장을 하지 않는다")
    fun prepareAlreadySent() {
        // given
        every { notificationLogRepository.exists(7L, NotificationType.WEEKEND_EXPLORE, businessDate) } returns true

        // when
        val result: PreparedNotification? = service.prepare(target, NotificationType.WEEKEND_EXPLORE, businessDate)

        // then
        result.shouldBeNull()
        verify(exactly = 0) { pushNotificationSender.send(any(), any(), any(), any()) }
        verify(exactly = 0) { notificationLogRepository.save(any()) }
    }

    @Test
    @DisplayName("이력이 없으면 prepare 는 정확한 키로 조회한 뒤 발송 대기 건을 만든다")
    fun prepareNotSent() {
        // given
        every { notificationLogRepository.exists(any(), any(), any()) } returns false

        // when
        val result: PreparedNotification? = service.prepare(target, NotificationType.WEEKEND_EXPLORE, businessDate)

        // then
        val prepared: PreparedNotification = result.shouldNotBeNull()
        prepared.target shouldBe target
        prepared.type shouldBe NotificationType.WEEKEND_EXPLORE
        prepared.businessDate shouldBe businessDate
        prepared.message.title.shouldNotBeBlank()
        verify(exactly = 1) { notificationLogRepository.exists(7L, NotificationType.WEEKEND_EXPLORE, businessDate) }
        verify(exactly = 0) { pushNotificationSender.send(any(), any(), any(), any()) }
    }
}
