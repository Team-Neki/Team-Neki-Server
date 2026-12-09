package com.neki.domain.notification

import com.neki.domain.notification.models.MessageTone
import java.time.LocalDate

/**
 * fileName       : ToneAssignmentPolicy
 * author         : darren
 * date           : 2026. 12. 9.
 * description    : 사용자와 발송일로 알림 톤을 배정한다.
 *   tone = MessageTone.entries[ floorMod(floorMod(userId, 3) + floorMod(epochDay, 3), 3) ]
 *   각 항을 먼저 mod 3 으로 줄여 더하므로 Long 덧셈 오버플로가 없고, 같은 유저도 발송일마다 톤이 순환한다.
 */
object ToneAssignmentPolicy {
    fun assign(userId: Long, businessDate: LocalDate): MessageTone = MessageTone.entries[
        Math.floorMod(Math.floorMod(userId, 3) + Math.floorMod(businessDate.toEpochDay(), 3), 3),
    ]
}
