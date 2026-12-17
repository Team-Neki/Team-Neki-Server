package com.neki.batch.notification.step.processor

import com.neki.batch.notification.application.NotificationSendService
import com.neki.domain.notification.models.NotificationType
import com.neki.domain.notification.models.PreparedNotification
import com.neki.domain.notification.models.SendTarget
import org.springframework.batch.item.ItemProcessor
import java.time.LocalDate

/**
 * fileName       : NotificationItemProcessor
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 발송 판정은 NotificationSendService.prepare 에 위임한다. 중복(같은 user, type, businessDate 이력)이면
 *   null 을 돌려 청크에서 걸러진다. businessDate 가 Job 파라미터라 @StepScope 빈으로만 생성한다.
 *
 *   open 인 이유: @StepScope 빈 반환 타입을 이 클래스로 선언해 CGLIB 클래스 프록시가 만들어진다.
 *   kotlin-spring 플러그인은 @Component/@Configuration 계열만 열어 주므로 이 클래스를 open 으로 두지 않으면
 *   Spring 이 final 클래스를 subclass 하지 못해 컨텍스트 기동이 실패한다(Cannot subclass final class).
 *   구체 클래스로 선언하는 이유는 인터페이스 반환 시 Spring Batch 가 기동마다 'is an interface' WARN 을 남기기 때문이다.
 *   원본: Team-Neki-Notification NotificationStepFactory.kt 의 NotificationItemProcessor
 */
open class NotificationItemProcessor(
    private val type: NotificationType,
    private val businessDate: LocalDate,
    private val sendService: NotificationSendService,
) : ItemProcessor<SendTarget, PreparedNotification> {

    override fun process(item: SendTarget): PreparedNotification? = sendService.prepare(item, type, businessDate)
}
