package com.neki.batch.notification.application

import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.notification.NotificationProcessor
import com.neki.domain.notification.external.PushNotificationSender
import com.neki.domain.notification.models.NotificationHist
import com.neki.domain.notification.models.NotificationLog
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.PreparedNotification
import com.neki.domain.notification.models.PushSendStatus
import com.neki.domain.notification.models.SendDecision
import com.neki.domain.notification.models.SendTarget
import com.neki.domain.notification.repository.NotificationHistRepository
import com.neki.domain.notification.repository.NotificationLogRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.Instant
import java.time.LocalDate

/**
 * fileName       : NotificationSendService
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : 정기 알림 1건 처리. 중복 판정 후 발송하고 notification_log 에 결과를 남기며,
 *                  성공 건만 TB_NOTIFICATION_HIST 에 best-effort 로 적재한다. 트랜잭션 경계는 호출자(Step 청크)가 소유한다.
 *                  NotificationItemProcessor 가 prepare 를, NotificationStepConfig 의 writer 가 dispatch 를 호출한다
 */
@Component
class NotificationSendService(
    private val notificationLogRepository: NotificationLogRepository,
    private val notificationHistRepository: NotificationHistRepository,
    private val pushNotificationSender: PushNotificationSender,
    private val transactionRunner: TransactionRunner,
) {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    /**
     * 같은 (userId, type, businessDate) 이력이 있으면 결과와 무관하게 스킵(null)하고,
     * 없으면 톤 배정과 문구 렌더링을 마친 발송 대기 건을 만든다.
     */
    fun prepare(target: SendTarget, type: NotificationType, businessDate: LocalDate): PreparedNotification? {
        val alreadySent: Boolean = notificationLogRepository.exists(target.userId, type, businessDate)
        val decision: SendDecision = NotificationProcessor.decide(target, type, alreadySent, businessDate)
        return when (decision) {
            is SendDecision.Send -> PreparedNotification(
                target = target,
                type = type,
                message = decision.message,
                businessDate = businessDate,
            )
            is SendDecision.Skip -> null
        }
    }

    /**
     * 발송하고 결과(SUCCESS/FAILED)를 notification_log 에 남긴다. 성공 건만 발송 이력을 적재한다.
     * FCM 미설정(PUSH_NOT_CONFIGURED)은 전파해 당일 중복 방지 키를 소진하지 않는다.
     * notification_log 저장 실패는 전파한다(호출자 트랜잭션이 롤백되어 다음 실행에서 다시 처리된다).
     */
    fun dispatch(prepared: PreparedNotification): PushSendStatus {
        val status: PushSendStatus = send(prepared)
        val sentAt: Instant = Instant.now()
        notificationLogRepository.save(
            NotificationLog.of(
                target = prepared.target,
                type = prepared.type,
                message = prepared.message,
                businessDate = prepared.businessDate,
                sendStatus = status,
                sentAt = sentAt,
            ),
        )
        if (status == PushSendStatus.SUCCESS) {
            recordHist(prepared)
        }
        return status
    }

    /**
     * PUSH_NOT_CONFIGURED 만 전파하고 그 밖의 Exception 은 FAILED 로 흡수한다. Error 는 흡수하지 않는다.
     * 어댑터는 FirebaseMessagingException(-> PUSH_SEND_FAILED) 일 때만 앞 8자로 마스킹한 토큰과 stacktrace 를 ERROR 로 남기므로,
     * 여기서는 PUSH_SEND_FAILED 는 요약만, 그 밖의 예외는 stacktrace 를 함께 남긴다. 토큰은 남기지 않는다.
     */
    private fun send(prepared: PreparedNotification): PushSendStatus = try {
        pushNotificationSender.send(prepared.target.fcmToken, prepared.message.title, prepared.message.body, null)
        PushSendStatus.SUCCESS
    } catch (e: Exception) {
        if (e is BusinessException && e.resultCode == ResultCode.PUSH_NOT_CONFIGURED) {
            throw e
        }
        if (e is BusinessException && e.resultCode == ResultCode.PUSH_SEND_FAILED) {
            log.warn(
                "notification push failed: userId={}, type={}, businessDate={}, cause={}",
                prepared.target.userId,
                prepared.type,
                prepared.businessDate,
                e.toString(),
            )
        } else {
            log.warn(
                "notification push failed unexpectedly: userId={}, type={}, businessDate={}",
                prepared.target.userId,
                prepared.type,
                prepared.businessDate,
                e,
            )
        }
        PushSendStatus.FAILED
    }

    /**
     * 발송 이력(TB_NOTIFICATION_HIST)을 best-effort 로 적재한다. 실패해도 발송 결과와 notification_log 는 유지한다.
     *
     * 바깥(청크) 트랜잭션에 참여한 채 JPA save 가 실패하면 예외를 잡아도 트랜잭션이 rollback-only 로 표시되어
     * 커밋 시 UnexpectedRollbackException 이 나고, PostgreSQL 은 실패한 statement 하나가 트랜잭션 전체를 abort 시킨다.
     * 그래서 REQUIRES_NEW 로 커넥션과 트랜잭션을 분리하고(이관 전 Notification 앱과 같은 격리),
     * try/catch 는 runNew 바깥에 두어 새 트랜잭션의 롤백까지 끝난 뒤 예외를 흡수한다.
     *
     * hist 는 REQUIRES_NEW 라 바깥(log) 커밋보다 먼저 커밋될 수 있다. 바깥 커밋이 실패하면 hist 만 남고
     * 다음 실행에서 재발송과 hist 중복이 생길 수 있다(이관 전 Notification 앱과 같은 성질).
     * title 이 컬럼 길이(100)를 넘으면 자르지 않고 저장 실패로 흡수한다.
     */
    private fun recordHist(prepared: PreparedNotification) {
        try {
            transactionRunner.runNew {
                notificationHistRepository.save(
                    NotificationHist(
                        userId = prepared.target.userId,
                        type = prepared.type.name,
                        title = prepared.message.title,
                        body = prepared.message.body,
                        link = null,
                    ),
                )
            }
        } catch (e: Exception) {
            log.warn(
                "notification hist save failed (ignored): userId={}, type={}, businessDate={}",
                prepared.target.userId,
                prepared.type,
                prepared.businessDate,
                e,
            )
        }
    }
}
