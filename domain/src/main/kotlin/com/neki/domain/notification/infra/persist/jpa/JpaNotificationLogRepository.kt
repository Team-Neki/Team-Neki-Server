package com.neki.domain.notification.infra.persist.jpa

import com.neki.domain.notification.models.NotificationLog
import com.neki.domain.notification.models.NotificationType
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDate

/**
 * fileName       : JpaNotificationLogRepository
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : 정기 알림 발송 이력 JPA Repository
 */
interface JpaNotificationLogRepository : JpaRepository<NotificationLog, Long> {

    fun existsByUserIdAndNotificationTypeAndBusinessDate(
        userId: Long,
        notificationType: NotificationType,
        businessDate: LocalDate,
    ): Boolean
}
