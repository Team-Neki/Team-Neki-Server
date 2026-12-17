package com.neki.domain.notification.infra.persist

import com.neki.domain.notification.infra.persist.jpa.JpaNotificationRepository
import com.neki.domain.notification.models.Notification
import com.neki.domain.notification.repository.NotificationRepository
import org.springframework.data.domain.Limit
import org.springframework.stereotype.Repository

@Repository
class NotificationRepositoryAdapter(private val jpaRepository: JpaNotificationRepository) : NotificationRepository {

    override fun findByUserId(userId: Long): Notification? = jpaRepository.findByUserId(userId)

    override fun save(notification: Notification): Notification = jpaRepository.save(notification)

    override fun deleteByUserId(userId: Long) = jpaRepository.deleteByUserId(userId)

    override fun findPushAgreedAfter(afterUserId: Long, limit: Int): List<Notification> {
        require(limit > 0) { "limit must be positive: $limit" }
        return jpaRepository.findByPushAgreedTrueAndUserIdGreaterThanOrderByUserIdAsc(afterUserId, Limit.of(limit))
    }
}
