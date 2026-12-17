package com.neki.batch.notification.step.reader

import com.neki.domain.notification.models.SendTarget
import org.springframework.batch.item.ItemReader

/**
 * fileName       : NotificationItemReader
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 동의자 keyset 페이지를 당겨 발송 대상을 1건씩 흘려보내는 ItemReader.
 *   단일 스레드 Step 전제이며 상태(버퍼, 커서)를 가지므로 @StepScope 빈으로만 생성한다(실행마다 새 인스턴스).
 *
 *   소진과 커서는 걸러지기 전 원시 페이지로 판정한다. 한 페이지가 photo 조건으로 전부 걸러져 targets 가 비어도
 *   scannedCount 가 pageSize 면 다음 페이지를 계속 읽는다(걸러진 결과로 판정하면 뒤쪽 대상을 놓치고 조기 종료한다).
 *   findPushAgreedAfter 는 user_id > afterUserId 엄격 비교라 커서가 매 페이지 전진하므로 무한 루프가 없다.
 *
 *   open 인 이유: @StepScope 빈 반환 타입을 이 클래스로 선언해 CGLIB 클래스 프록시가 만들어진다.
 *   kotlin-spring 플러그인은 @Component/@Configuration 계열만 열어 주므로 이 클래스를 open 으로 두지 않으면
 *   Spring 이 final 클래스를 subclass 하지 못해 컨텍스트 기동이 실패한다(Cannot subclass final class).
 *   구체 클래스로 선언하는 이유는 인터페이스 반환 시 Spring Batch 가 기동마다 'is an interface' WARN 을 남기기 때문이다.
 *   원본: Team-Neki-Notification NotificationStepFactory.kt 의 PagingSendTargetItemReader
 */
open class NotificationItemReader(private val pageSize: Int, private val source: SendTargetPageSource) :
    ItemReader<SendTarget> {

    private val buffer: ArrayDeque<SendTarget> = ArrayDeque()
    private var cursor: Long = 0L
    private var exhausted: Boolean = false

    override fun read(): SendTarget? {
        while (buffer.isEmpty() && !exhausted) {
            val page: SendTargetPage = source.fetch(cursor, pageSize)
            if (page.scannedCount == 0) {
                exhausted = true
            } else {
                cursor = requireNotNull(page.lastScannedUserId) { "scannedCount > 0 이면 lastScannedUserId 가 있어야 합니다" }
                buffer.addAll(page.targets)
                if (page.scannedCount < pageSize) {
                    exhausted = true
                }
            }
        }
        return buffer.removeFirstOrNull()
    }

    companion object {
        /** 읽을 대상이 없는 리더(공휴일 비발송일). 첫 read() 가 null 이라 Step 은 0건으로 COMPLETED 다 */
        fun empty(): NotificationItemReader =
            NotificationItemReader(1) { _: Long, _: Int -> SendTargetPage(emptyList(), 0, null) }
    }
}

/**
 * 원시 동의자 페이지 하나의 결과.
 * targets 는 photo 조건으로 거른 발송 대상, scannedCount 와 lastScannedUserId 는 거르기 전 원시 페이지 기준이다.
 */
data class SendTargetPage(val targets: List<SendTarget>, val scannedCount: Int, val lastScannedUserId: Long?)

/** user_id > afterUserId 인 동의자를 user_id 오름차순으로 limit 명 읽어 거른 페이지 */
fun interface SendTargetPageSource {
    fun fetch(afterUserId: Long, limit: Int): SendTargetPage
}
