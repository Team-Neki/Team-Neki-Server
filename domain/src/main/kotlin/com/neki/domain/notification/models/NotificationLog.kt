package com.neki.domain.notification.models

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.time.LocalDate

/**
 * fileName       : NotificationLog
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : 정기 알림 배치 발송 이력 (notification_log, V55). 발송 결과(SUCCESS/FAILED/SKIPPED)를 모두 남기며
 *   (user_id, notification_type, business_date) 가 중복 발송 방지 키다. 사용자 알림 탭용 이력은 NotificationHist 로 별개다.
 *   테이블명은 Notification 앱 폐기 전까지 TB_ 접두 없이 유지한다. created_at/updated_at 이 없어 BaseTimeEntity 를 상속하지 않는다.
 */
@Entity
@Table(
    name = "notification_log",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uq_notification_log_user_type_date",
            columnNames = ["user_id", "notification_type", "business_date"],
        ),
    ],
    indexes = [Index(name = "ix_notification_log_business_date", columnList = "business_date")],
)
class NotificationLog(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "user_id", nullable = false)
    val userId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 32)
    val notificationType: NotificationType,

    @Enumerated(EnumType.STRING)
    @Column(name = "message_tone", nullable = false, length = 16)
    val messageTone: MessageTone,

    @Column(name = "variable_applied", nullable = false)
    val variableApplied: Boolean,

    @Column(name = "title", nullable = false, length = 255)
    val title: String,

    @Column(name = "body", nullable = false, length = 500)
    val body: String,

    @Column(name = "business_date", nullable = false)
    val businessDate: LocalDate,

    // 컬럼명은 Notification 앱이 만든 fcm_result 그대로 두고, 모델 이름만 기술 중립으로 쓴다.
    @Enumerated(EnumType.STRING)
    @Column(name = "fcm_result", nullable = false, length = 16)
    val sendStatus: PushSendStatus,

    @Column(name = "sent_at", nullable = false)
    val sentAt: Instant,
) {
    companion object {
        fun of(
            target: SendTarget,
            type: NotificationType,
            message: RenderedMessage,
            businessDate: LocalDate,
            sendStatus: PushSendStatus,
            sentAt: Instant,
        ): NotificationLog = NotificationLog(
            userId = target.userId,
            notificationType = type,
            messageTone = message.actualTone,
            variableApplied = message.variableApplied,
            title = message.title,
            body = message.body,
            businessDate = businessDate,
            sendStatus = sendStatus,
            sentAt = sentAt,
        )
    }
}
