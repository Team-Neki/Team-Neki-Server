package com.neki.batch

import com.neki.batch.notification.job.NotificationJobConfig
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.springframework.batch.core.Job
import org.springframework.batch.core.explore.JobExplorer
import org.springframework.batch.core.job.builder.JobBuilder
import org.springframework.batch.core.launch.support.RunIdIncrementer
import org.springframework.batch.core.repository.JobRepository
import org.springframework.batch.core.step.builder.StepBuilder
import org.springframework.batch.repeat.RepeatStatus
import org.springframework.boot.SpringApplication
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.transaction.PlatformTransactionManager

/**
 * Prefect 가 의존하는 계약: 기동 시 Job 을 실행하고 그 상태가 프로세스 종료 코드가 된다.
 * main 의 exitProcess(SpringApplication.exit(context)) 와 같은 경로를 밟되 JVM 은 끝내지 않는다.
 * 다른 테스트의 캐시된 컨텍스트와 H2 를 공유하지 않도록 테스트마다 별도 DB 이름을 쓴다.
 */
class ExitCodeTest {

    @Test
    fun `완료된 Job 은 종료 코드 0`() {
        val context: ConfigurableApplicationContext = boot(TestJobsConfig.SUCCEEDING_JOB, db = "ok")

        SpringApplication.exit(context) shouldBe 0
    }

    @Test
    fun `실패한 Job 은 0 이 아닌 종료 코드`() {
        val context: ConfigurableApplicationContext = boot(TestJobsConfig.FAILING_JOB, db = "fail")

        SpringApplication.exit(context) shouldNotBe 0
    }

    @Test
    fun `같은 businessDate 로 두 번 기동하면 둘 다 성공하고 새 JobInstance 로 돈다`() {
        SpringApplication.exit(boot(TestJobsConfig.SUCCEEDING_JOB, db = "rerun")) shouldBe 0

        val second: ConfigurableApplicationContext = boot(TestJobsConfig.SUCCEEDING_JOB, db = "rerun")
        val instances: Long = second.getBean(JobExplorer::class.java).getJobInstanceCount(TestJobsConfig.SUCCEEDING_JOB)
        SpringApplication.exit(second) shouldBe 0

        instances shouldBe 2
    }

    @Test
    fun `실패한 뒤 같은 인자로 다시 기동해도 재시작이 아니라 새 JobInstance 로 돈다`() {
        SpringApplication.exit(boot(TestJobsConfig.FAILING_JOB, db = "retry")) shouldNotBe 0

        val second: ConfigurableApplicationContext = boot(TestJobsConfig.FAILING_JOB, db = "retry")
        val instances: Long =
            second.getBean(JobExplorer::class.java).getJobInstanceCount(TestJobsConfig.FAILING_JOB)
        SpringApplication.exit(second) shouldNotBe 0

        instances shouldBe 2
    }

    @Test
    fun `없는 잡 이름이면 기동 자체가 실패한다`() {
        val error: Throwable = shouldThrowAny { boot("unknownJob", db = "unknown") }

        error.stackTraceToString() shouldContain "No job found with name 'unknownJob'"
    }

    @Test
    fun `알림 Job 3개는 대상이 없으면 종료 코드 0`() {
        // holidayExploreJob 은 빈 TB_HOLIDAY 라 소진 WARN 을 남겨도 계속 돈다
        listOf(
            NotificationJobConfig.WEEKLY_REMINDER_JOB,
            NotificationJobConfig.WEEKEND_EXPLORE_JOB,
            NotificationJobConfig.HOLIDAY_EXPLORE_JOB,
        ).forEach { jobName: String ->
            SpringApplication.exit(boot(jobName, db = "notification-$jobName")) shouldBe 0
        }
    }

    @Test
    fun `알림 Job 을 businessDate 없이 기동하면 0 이 아닌 종료 코드`() {
        val context: ConfigurableApplicationContext =
            boot(NotificationJobConfig.WEEKEND_EXPLORE_JOB, db = "no-date", businessDate = null)

        SpringApplication.exit(context) shouldNotBe 0
    }

    @Test
    fun `알림 Job 은 직전 실행의 businessDate 를 이월하지 않아 두 번째 기동에서 빼면 0 이 아닌 종료 코드`() {
        SpringApplication.exit(boot(NotificationJobConfig.WEEKEND_EXPLORE_JOB, db = "carry")) shouldBe 0

        val second: ConfigurableApplicationContext =
            boot(NotificationJobConfig.WEEKEND_EXPLORE_JOB, db = "carry", businessDate = null)

        SpringApplication.exit(second) shouldNotBe 0
    }

    // 운영과 같이 커맨드라인 인자로 넘긴다. properties() 는 기본값이라 application-test.yml 에 덮이고,
    // profiles() 는 application.yaml 의 local 을 대체하지 않고 더하므로 둘 다 쓰지 않는다.
    // --옵션은 JobParameters 에서 빠지고 businessDate=… 만 들어간다
    // businessDate 가 null 이면 인자를 빼고 기동한다
    private fun boot(
        jobName: String,
        db: String,
        businessDate: String? = "2026-09-23",
    ): ConfigurableApplicationContext {
        val args: List<String> = listOfNotNull(
            "--spring.profiles.active=test",
            "--spring.batch.job.enabled=true",
            "--spring.batch.job.name=$jobName",
            "--spring.datasource.url=jdbc:h2:mem:exitcode-$db;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
            businessDate?.let { date: String -> "businessDate=$date" },
        )
        return SpringApplicationBuilder(NekiBatchApplication::class.java, TestJobsConfig::class.java)
            .run(*args.toTypedArray())
    }

    /**
     * 실제 잡과 같이 RunIdIncrementer 를 둔다. incrementer 가 없는 잡은 반대로 FAILED 인스턴스를 같은 인자로
     * 재시작(restart)하므로, 이 설정이 빠지면 "새 JobInstance" 테스트가 의미를 잃는다.
     * 종료 코드 계약만 보는 테스트라 실제 잡(searchIndexJob) 대신 no-op 잡과 실패 잡을 쓴다.
     */
    @TestConfiguration
    class TestJobsConfig {

        @Bean(SUCCEEDING_JOB)
        fun succeedingJob(jobRepository: JobRepository, transactionManager: PlatformTransactionManager): Job =
            JobBuilder(SUCCEEDING_JOB, jobRepository)
                .incrementer(RunIdIncrementer())
                .start(
                    StepBuilder("succeedingStep", jobRepository)
                        .tasklet({ _, _ -> RepeatStatus.FINISHED }, transactionManager)
                        .build(),
                )
                .build()

        @Bean(FAILING_JOB)
        fun failingJob(jobRepository: JobRepository, transactionManager: PlatformTransactionManager): Job =
            JobBuilder(FAILING_JOB, jobRepository)
                .incrementer(RunIdIncrementer())
                .start(
                    StepBuilder("failingStep", jobRepository)
                        .tasklet({ _, _ -> throw IllegalStateException("의도된 실패") }, transactionManager)
                        .build(),
                )
                .build()

        companion object {
            const val SUCCEEDING_JOB = "succeedingJob"
            const val FAILING_JOB = "failingJob"
        }
    }
}
