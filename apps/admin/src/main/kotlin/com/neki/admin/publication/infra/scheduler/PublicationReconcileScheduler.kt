package com.neki.admin.publication.infra.scheduler

import com.neki.admin.publication.application.AdminPublicationFacade
import com.neki.domain.publication.models.PublicationFeature
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 매분 스케줄을 켠 기능의 활성 버전이 지금 prefix 아래에 같은 내용으로 있는지 확인하고, 없거나 다르면 다시 올린다.
 * 주기(schedule_interval_minutes)가 되지 않은 기능은 건너뛴다. 기능 하나가 실패해도 나머지는 계속 돈다.
 * 테스트는 admin.publication.reconcile-cron 을 "-" 로 꺼 두고 [reconcile] 을 직접 부른다.
 *
 * ponytail: 분산 락이 없다. admin-api 는 replica 1 개다. 롤링 업데이트로 두 pod 가 잠깐 겹쳐도 발행 설정 행 락과
 * 주기 재확인으로 보통 한쪽만 올리고, 두 번 올리더라도 같은 키에 같은 본문이라 멱등이다. replica 를 늘리면 ShedLock 같은 락을 둔다.
 */
@Component
class PublicationReconcileScheduler(private val facade: AdminPublicationFacade) {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "\${admin.publication.reconcile-cron:0 * * * * *}")
    fun reconcile() {
        // 실행 시각이 초 단위로 밀려도 주기가 1분씩 늦어지지 않게 분 단위로 자른다
        val now: LocalDateTime = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
        PublicationFeature.entries.forEach { feature ->
            runCatching { facade.reconcile(feature, now) }
                .onFailure { log.error("[PUBLICATION] scheduled reconcile failed feature={}", feature, it) }
        }
    }
}
