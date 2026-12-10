package com.neki.batch.notification.application

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.notification.external.PushNotificationSender
import com.neki.domain.notification.infra.persist.jpa.JpaNotificationHistRepository
import com.neki.domain.notification.infra.persist.jpa.JpaNotificationLogRepository
import com.neki.domain.notification.models.MessageTone
import com.neki.domain.notification.models.NotificationLog
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.PreparedNotification
import com.neki.domain.notification.models.PushSendStatus
import com.neki.domain.notification.models.RenderedMessage
import com.neki.domain.notification.models.SendTarget
import com.neki.domain.notification.repository.NotificationHistRepository
import com.neki.domain.notification.repository.NotificationLogRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate

/**
 * fileName       : NotificationHistBestEffortTest
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : 바깥(청크) 트랜잭션 안에서 dispatch 할 때 hist 저장 실패가 notification_log 커밋을 막지 않는지 H2 로 확인한다.
 *                  한계: H2 는 PostgreSQL 의 "실패한 statement 가 트랜잭션 전체를 abort" 동작을 재현하지 않는다.
 *                  여기서 증명하는 범위는 REQUIRES_NEW 분리가 Spring 의 rollback-only 전파(UnexpectedRollbackException)를
 *                  막는 데까지다. 설정은 SearchIndexJobTest 와 같아 컨텍스트 캐시를 공유한다
 */
@SpringBootTest
@ActiveProfiles("test")
class NotificationHistBestEffortTest {

    @Autowired
    private lateinit var notificationSendService: NotificationSendService

    @Autowired
    private lateinit var notificationLogRepository: NotificationLogRepository

    @Autowired
    private lateinit var notificationHistRepository: NotificationHistRepository

    @Autowired
    private lateinit var transactionRunner: TransactionRunner

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    @Autowired
    private lateinit var jpaNotificationLogRepository: JpaNotificationLogRepository

    @Autowired
    private lateinit var jpaNotificationHistRepository: JpaNotificationHistRepository

    private val businessDate: LocalDate = LocalDate.of(2026, 9, 22)

    @AfterEach
    fun tearDown() {
        jpaNotificationHistRepository.deleteAllInBatch()
        jpaNotificationLogRepository.deleteAllInBatch()
    }

    @Test
    @DisplayName("hist 저장이 실패해도 바깥 트랜잭션은 커밋되어 log 만 남는다")
    fun histFailureDoesNotRollbackLog() {
        // given: hist title 컬럼(100)을 넘는 제목이라 hist insert 가 실패한다. log title 컬럼(255)에는 들어간다
        val service: NotificationSendService = serviceWithSucceedingSender()
        val prepared: PreparedNotification = prepared(title = "가".repeat(150))

        // when: Step 청크처럼 바깥 트랜잭션 안에서 dispatch 한다
        val status: PushSendStatus? = TransactionTemplate(transactionManager).execute { service.dispatch(prepared) }

        // then
        status shouldBe PushSendStatus.SUCCESS
        val logs: List<NotificationLog> = jpaNotificationLogRepository.findAll()
        logs shouldHaveSize 1
        logs[0].sendStatus shouldBe PushSendStatus.SUCCESS
        jpaNotificationHistRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("정상 제목이면 log 와 hist 가 모두 남는다")
    fun histSavedOnSuccess() {
        // given
        val service: NotificationSendService = serviceWithSucceedingSender()
        val prepared: PreparedNotification = prepared(title = "주말 전 포토부스 확인하기")

        // when
        TransactionTemplate(transactionManager).execute { service.dispatch(prepared) }

        // then
        jpaNotificationLogRepository.count() shouldBe 1L
        jpaNotificationHistRepository.count() shouldBe 1L
    }

    @Test
    @DisplayName("Firebase 설정이 없는 실제 빈은 PUSH_NOT_CONFIGURED 를 전파하고 log 를 남기지 않는다")
    fun pushNotConfiguredWithRealBean() {
        // given: batch 컨텍스트는 com.neki.config.firebase 를 스캔하지 않아 FirebaseMessaging 빈이 없다
        val prepared: PreparedNotification = prepared(title = "주말 전 포토부스 확인하기")

        // when
        val thrown: BusinessException = shouldThrow<BusinessException> {
            TransactionTemplate(transactionManager).execute { notificationSendService.dispatch(prepared) }
        }

        // then
        thrown.resultCode shouldBe ResultCode.PUSH_NOT_CONFIGURED
        jpaNotificationLogRepository.count() shouldBe 0L
        jpaNotificationHistRepository.count() shouldBe 0L
    }

    private fun serviceWithSucceedingSender(): NotificationSendService = NotificationSendService(
        notificationLogRepository = notificationLogRepository,
        notificationHistRepository = notificationHistRepository,
        pushNotificationSender = object : PushNotificationSender {
            override fun send(token: String, title: String, body: String, link: String?): String = "message-id"
        },
        transactionRunner = transactionRunner,
    )

    private fun prepared(title: String): PreparedNotification = PreparedNotification(
        target = SendTarget(userId = 7L, fcmToken = "token-7"),
        type = NotificationType.WEEKEND_EXPLORE,
        message = RenderedMessage(
            title = title,
            body = "본문",
            actualTone = MessageTone.INFORMATIVE,
            variableApplied = false,
        ),
        businessDate = businessDate,
    )
}
