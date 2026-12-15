package com.neki.batch.notification.step.reader

import com.neki.domain.notification.RecentUploadDayLabel
import com.neki.domain.notification.client.PhotoClient
import com.neki.domain.notification.models.MessageVariable
import com.neki.domain.notification.models.Notification
import com.neki.domain.notification.models.SendTarget
import com.neki.domain.notification.repository.NotificationRepository
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * fileName       : NotificationTargetReader
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 알림 종류별 발송 대상 페이지. push 동의자를 user_id keyset 으로 limit 명 읽고(원시 페이지)
 *   PhotoClient 로 거른다. 동의 규칙의 단일 출처는 NotificationRepository.findPushAgreedAfter 다.
 *   scannedCount, lastScannedUserId 는 거르기 전 원시 페이지 기준이고(SendTargetPagingReader 참고),
 *   targets 는 원시 페이지의 user_id 오름차순을 유지한다. 원시 페이지가 비면 PhotoClient 를 부르지 않는다.
 *   업로드 구간은 businessDate(LocalDate) 의 0시로만 만들어 JVM 타임존에 기대지 않는다.
 *   원본: Team-Neki-Notification adapter/out/read 의 WeekendExplore/WeeklyReminder/HolidayExploreTargetReader 와
 *   TargetReaderSupport. 원본은 SQL EXISTS 로 걸렀고 여기서는 페이지 단위 IN 조회로 거른다.
 */
@Component
class NotificationTargetReader(
    private val notificationRepository: NotificationRepository,
    private val photoClient: PhotoClient,
) {

    /** WEEKEND_EXPLORE: 동의자 전원. 문구 변수 없음 */
    fun weekendPage(afterUserId: Long, limit: Int): SendTargetPage {
        val agreed: List<Notification> = notificationRepository.findPushAgreedAfter(afterUserId, limit)
        return page(agreed, agreed.map { notification: Notification -> target(notification) })
    }

    /**
     * WEEKLY_REMINDER: businessDate 7일 전 하루 [00:00, 다음 날 00:00) 에 사진을 올린 동의자.
     * {최근 업로드 요일} 은 마지막 업로드 날짜의 요일이다. 원본과 같이 마지막 업로드에 상한을 두지 않는다
     * (7일 전 이후 업로드가 있으면 그 날 기준). 마지막 업로드가 없으면 null 이고 렌더러가 fallbackTone 으로 대체한다.
     */
    fun weeklyPage(businessDate: LocalDate, afterUserId: Long, limit: Int): SendTargetPage {
        val agreed: List<Notification> = notificationRepository.findPushAgreedAfter(afterUserId, limit)
        if (agreed.isEmpty()) {
            return page(agreed, emptyList())
        }
        val uploadDay: LocalDate = businessDate.minusDays(WEEKLY_LOOKBACK_DAYS)
        val uploaded: Set<Long> = photoClient.findUserIdsUploadedBetween(
            agreed.map { notification: Notification -> notification.userId },
            uploadDay.atStartOfDay(),
            uploadDay.plusDays(1).atStartOfDay(),
        )
        if (uploaded.isEmpty()) {
            return page(agreed, emptyList())
        }
        val lastUploadedAt: Map<Long, LocalDateTime> = photoClient.findLastUploadedAt(uploaded)
        val targets: List<SendTarget> = agreed
            .filter { notification: Notification -> notification.userId in uploaded }
            .map { notification: Notification ->
                val label: String? = lastUploadedAt[notification.userId]
                    ?.toLocalDate()
                    ?.let(RecentUploadDayLabel::of)
                target(notification, mapOf(MessageVariable.RECENT_UPLOAD_DAY to label))
            }
        return page(agreed, targets)
    }

    /**
     * HOLIDAY_EXPLORE: [businessDate 1개월 전 00:00, businessDate 다음 날 00:00) 에 사진을 올린 동의자.
     * 원본은 상한이 없었다. 상한은 과거 날짜로 실행할 때만 결과를 바꾼다(그 날 이후 업로드는 세지 않음).
     */
    fun holidayPage(businessDate: LocalDate, holidayName: String, afterUserId: Long, limit: Int): SendTargetPage {
        val agreed: List<Notification> = notificationRepository.findPushAgreedAfter(afterUserId, limit)
        if (agreed.isEmpty()) {
            return page(agreed, emptyList())
        }
        val uploaded: Set<Long> = photoClient.findUserIdsUploadedBetween(
            agreed.map { notification: Notification -> notification.userId },
            businessDate.minusMonths(1).atStartOfDay(),
            businessDate.plusDays(1).atStartOfDay(),
        )
        val targets: List<SendTarget> = agreed
            .filter { notification: Notification -> notification.userId in uploaded }
            .map { notification: Notification ->
                target(notification, mapOf(MessageVariable.HOLIDAY_NAME to holidayName))
            }
        return page(agreed, targets)
    }

    private fun page(agreed: List<Notification>, targets: List<SendTarget>): SendTargetPage = SendTargetPage(
        targets = targets,
        scannedCount = agreed.size,
        lastScannedUserId = agreed.lastOrNull()?.userId,
    )

    private fun target(notification: Notification, variables: Map<MessageVariable, String?> = emptyMap()): SendTarget =
        SendTarget(
            userId = notification.userId,
            fcmToken = notification.deviceToken,
            variables = variables,
        )

    companion object {
        private const val WEEKLY_LOOKBACK_DAYS: Long = 7L
    }
}
