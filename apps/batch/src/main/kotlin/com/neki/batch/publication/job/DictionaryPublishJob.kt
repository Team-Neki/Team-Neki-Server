package com.neki.batch.publication.job

import com.neki.batch.publication.tasklet.PublishDictionaryTasklet
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.publication.external.PublicationStorage
import com.neki.domain.publication.repository.PublicationRepository
import com.neki.domain.publication.service.PublicationService
import org.springframework.batch.core.Job
import org.springframework.batch.core.JobParametersBuilder
import org.springframework.batch.core.Step
import org.springframework.batch.core.configuration.annotation.StepScope
import org.springframework.batch.core.job.builder.JobBuilder
import org.springframework.batch.core.repository.JobRepository
import org.springframework.batch.core.step.builder.StepBuilder
import org.springframework.batch.core.step.tasklet.Tasklet
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager

/**
 * 검색 사전 발행 잡. Prefect 의 dictionary-publish flow 가 띄운다.
 *
 *   --spring.batch.job.name=dictionaryPublishJob version=3 actorId=12   # 버전 3 발행(어드민 발행 버튼)
 *   --spring.batch.job.name=dictionaryPublishJob                         # 스케줄 실행(2시간마다)
 *
 * run.id 만 올리는 incrementer 로 같은 인자도 매번 새 JobInstance 다. 같은 키에 같은 본문을 올리므로 다시 돌려도 결과가 같다.
 * RunIdIncrementer 는 쓰지 않는다. 직전 실행의 파라미터를 그대로 물려받아, 발행(version=3) 다음의 스케줄 실행(인자 없음)이
 * version=3 을 받아 실행마다 다시 발행하기 때문이다.
 * 같은 기능의 발행은 TB_PUBLICATION 행 락으로 줄 서고, Prefect deployment 의 concurrency_limit 도 1 이다.
 */
@Configuration("dictionaryPublishJobDefinition") // 기본 빈 이름이 Job 빈(dictionaryPublishJob)과 겹쳐 따로 준다
class DictionaryPublishJob {

    // apps:admin 과 같이 @Component 없는 도메인 서비스를 쓰는 앱이 등록한다
    @Bean
    fun publicationService(
        publicationRepository: PublicationRepository,
        publicationStorage: PublicationStorage,
    ): PublicationService = PublicationService(publicationRepository, publicationStorage)

    @Bean(JOB_NAME)
    fun dictionaryPublishJob(jobRepository: JobRepository, @Qualifier(STEP_NAME) step: Step): Job =
        JobBuilder(JOB_NAME, jobRepository)
            .incrementer { previous ->
                JobParametersBuilder().addLong(RUN_ID, (previous?.getLong(RUN_ID) ?: 0L) + 1).toJobParameters()
            }
            .start(step)
            .build()

    @Bean(STEP_NAME)
    fun publishDictionaryStep(
        jobRepository: JobRepository,
        transactionManager: PlatformTransactionManager,
        @Qualifier(TASKLET_NAME) tasklet: Tasklet,
    ): Step = StepBuilder(STEP_NAME, jobRepository)
        .tasklet(tasklet, transactionManager)
        .build()

    // 커맨드라인 잡 파라미터는 문자열로 들어온다. 반환 타입은 인터페이스여야 step scope 프록시를 만들 수 있다
    @Bean(TASKLET_NAME)
    @StepScope
    fun publishDictionaryTasklet(
        publicationService: PublicationService,
        transactionRunner: TransactionRunner,
        @Value("#{jobParameters['$PARAM_VERSION']}") version: String?,
        @Value("#{jobParameters['$PARAM_ACTOR_ID']}") actorId: String?,
    ): Tasklet = PublishDictionaryTasklet(
        publicationService,
        transactionRunner,
        version?.toInt(),
        actorId?.toLong(),
    )

    companion object {
        const val JOB_NAME = "dictionaryPublishJob"
        const val STEP_NAME = "publishDictionaryStep"
        const val TASKLET_NAME = "publishDictionaryTasklet"
        private const val RUN_ID = "run.id"

        /** 발행할 버전 번호. 없으면 스케줄 실행 */
        const val PARAM_VERSION = "version"

        /** 발행을 요청한 관리자 id. 이력의 actor 가 된다 */
        const val PARAM_ACTOR_ID = "actorId"
    }
}
