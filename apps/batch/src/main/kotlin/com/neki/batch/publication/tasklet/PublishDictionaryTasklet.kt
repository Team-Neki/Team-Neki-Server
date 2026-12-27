package com.neki.batch.publication.tasklet

import com.neki.core.transaction.TransactionRunner
import com.neki.domain.publication.dto.PublicationCommand
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationHistory
import com.neki.domain.publication.models.PublicationOutcome
import com.neki.domain.publication.service.PublicationService
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.batch.core.StepContribution
import org.springframework.batch.core.scope.context.ChunkContext
import org.springframework.batch.core.step.tasklet.Tasklet
import org.springframework.batch.repeat.RepeatStatus
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * version 이 있으면 그 버전을 발행하고(활성보다 낮으면 ROLLBACK), 없으면 스케줄 실행으로 활성 버전을 S3 와 맞춘다.
 *
 * 업로드 실패 이력은 잡이 실패해도 남아야 하므로 새 트랜잭션으로 커밋한 뒤 실패로 끝낸다.
 * 잡이 실패하면 종료 코드가 0 이 아니고 Prefect 가 flow run 실패로 알린다.
 */
class PublishDictionaryTasklet(
    private val publicationService: PublicationService,
    private val transactionRunner: TransactionRunner,
    private val version: Int?,
    private val actorId: Long?,
) : Tasklet {

    private val log: Logger = LoggerFactory.getLogger(javaClass)

    override fun execute(contribution: StepContribution, chunkContext: ChunkContext): RepeatStatus {
        val history: PublicationHistory? = transactionRunner.runNew {
            if (version != null) {
                publicationService.publish(PublicationCommand.Publish(FEATURE, version, actorId))
            } else {
                // 파드가 뜨는 시간이 매번 달라, 12:01 로 기록하면 14:00 실행이 120분이 안 됐다고 보고 건너뛴다. 예약 시각에 맞게 시 단위로 자른다
                publicationService.reconcile(FEATURE, LocalDateTime.now().truncatedTo(ChronoUnit.HOURS))
            }
        }
        log.info(
            "[PUBLICATION] feature={} version={} action={} result={} key={}",
            FEATURE,
            version,
            history?.action,
            history?.result,
            history?.s3Key,
        )
        check(history?.result != PublicationOutcome.FAILURE) { "upload failed: ${history?.message}" }
        return RepeatStatus.FINISHED
    }

    companion object {
        private val FEATURE = PublicationFeature.DICTIONARY
    }
}
