package com.neki.batch.notification.step.writer

import com.neki.batch.notification.application.NotificationSendService
import com.neki.domain.notification.models.PreparedNotification
import org.springframework.batch.item.Chunk
import org.springframework.batch.item.ItemWriter
import org.springframework.stereotype.Component

/**
 * fileName       : NotificationItemWriter
 * author         : darren
 * date           : 2026. 12. 15.
 * description    : 정기 알림 step 3개가 공유하는 writer. 무상태라 싱글톤 빈 하나를 쓴다.
 *   건마다 NotificationSendService.dispatch 로 발송하고 notification_log, hist 를 남긴다.
 */
@Component
class NotificationItemWriter(private val sendService: NotificationSendService) : ItemWriter<PreparedNotification> {

    override fun write(chunk: Chunk<out PreparedNotification>) {
        chunk.forEach { prepared: PreparedNotification -> sendService.dispatch(prepared) }
    }
}
