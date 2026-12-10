package com.neki.domain.notification.repository

import com.neki.domain.notification.models.Notification

interface NotificationRepository {
    fun findByUserId(userId: Long): Notification?

    fun save(notification: Notification): Notification

    fun deleteByUserId(userId: Long)

    /** 정기 알림 대상의 단일 출처. push_agreed = true 이고 user_id > afterUserId 인 행을 user_id 오름차순으로 limit 건. limit 은 1 이상 */
    fun findPushAgreedAfter(afterUserId: Long, limit: Int): List<Notification>
}
