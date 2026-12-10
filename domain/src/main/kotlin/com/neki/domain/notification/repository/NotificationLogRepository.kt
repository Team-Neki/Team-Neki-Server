package com.neki.domain.notification.repository

import com.neki.domain.notification.models.NotificationLog
import com.neki.domain.notification.models.NotificationType
import java.time.LocalDate

/**
 * fileName       : NotificationLogRepository
 * author         : darren
 * date           : 2026. 12. 10.
 * description    : 정기 알림 발송 이력 저장소. exists 는 발송 결과와 무관하게 키 존재만 본다(FAILED 도 당일 재발송하지 않음)
 */
interface NotificationLogRepository {

    fun exists(userId: Long, type: NotificationType, businessDate: LocalDate): Boolean

    fun save(log: NotificationLog): NotificationLog
}
