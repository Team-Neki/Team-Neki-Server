package com.neki.batch.publication.job

import com.neki.domain.publication.external.PublicationStorage
import com.neki.domain.publication.infra.persist.jpa.JpaPublicationHistoryRepository
import com.neki.domain.publication.infra.persist.jpa.JpaPublicationRepository
import com.neki.domain.publication.infra.persist.jpa.JpaPublicationVersionRepository
import com.neki.domain.publication.infra.storage.fake.FakePublicationStorageAdapter
import com.neki.domain.publication.models.Publication
import com.neki.domain.publication.models.PublicationAction
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationHistory
import com.neki.domain.publication.models.PublicationOutcome
import com.neki.domain.publication.models.PublicationVersion
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.batch.core.BatchStatus
import org.springframework.batch.core.Job
import org.springframework.batch.core.JobParametersBuilder
import org.springframework.batch.core.explore.JobExplorer
import org.springframework.batch.core.launch.JobLauncher
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * dictionaryPublishJob 을 H2 와 가짜 저장소로 끝까지 돌린다. 버전은 어드민이 만든다고 보고 직접 넣는다.
 */
@SpringBootTest
@ActiveProfiles("test")
class DictionaryPublishJobTest {

    @Autowired
    private lateinit var jobLauncher: JobLauncher

    @Autowired
    private lateinit var jobExplorer: JobExplorer

    @Autowired
    @Qualifier(DictionaryPublishJob.JOB_NAME)
    private lateinit var job: Job

    @Autowired
    private lateinit var publicationRepository: JpaPublicationRepository

    @Autowired
    private lateinit var versionRepository: JpaPublicationVersionRepository

    @Autowired
    private lateinit var historyRepository: JpaPublicationHistoryRepository

    @Autowired
    private lateinit var publicationStorage: PublicationStorage

    private val storage: FakePublicationStorageAdapter
        get() = publicationStorage as FakePublicationStorageAdapter

    private val feature = PublicationFeature.DICTIONARY

    @BeforeEach
    fun setUp() {
        historyRepository.deleteAll()
        publicationRepository.deleteAll()
        versionRepository.deleteAll()
        storage.clear()
        // 운영은 V55 가 넣는 행이다
        publicationRepository.save(Publication(feature, "search/dictionary", false, 60))
        (1..2).forEach { versionRepository.save(PublicationVersion.of(feature, it, """{"version":$it}""", null, 7L)) }
    }

    private fun launch(version: Int? = null, actorId: Long? = null): BatchStatus {
        val builder: JobParametersBuilder = JobParametersBuilder(jobExplorer).getNextJobParameters(job)
        version?.let { builder.addString(DictionaryPublishJob.PARAM_VERSION, it.toString()) }
        actorId?.let { builder.addString(DictionaryPublishJob.PARAM_ACTOR_ID, it.toString()) }
        return jobLauncher.run(job, builder.toJobParameters()).status
    }

    private fun publication(): Publication = publicationRepository.findById(feature).get()

    private fun version(number: Int): PublicationVersion = versionRepository.findByFeatureAndVersion(feature, number)!!

    // 최신순
    private fun history(): List<PublicationHistory> = historyRepository.findAll().sortedByDescending { it.id }

    private fun key(number: Int, prefix: String = "search/dictionary"): String =
        "$prefix/versions/$number/dictionary.json"

    @Test
    fun `버전을 주면 S3 에 올린 뒤 활성 버전을 바꾸고, 낮은 버전은 ROLLBACK 으로 남긴다`() {
        launch(version = 2, actorId = 12L) shouldBe BatchStatus.COMPLETED

        val stored: FakePublicationStorageAdapter.StoredObject = storage.objects.getValue(key(2))
        String(stored.body, Charsets.UTF_8) shouldBe version(2).content
        stored.contentType shouldBe "application/json; charset=utf-8"
        stored.sha256 shouldBe version(2).checksum
        publication().activeVersionId shouldBe version(2).id
        version(2).s3Key shouldBe key(2)
        with(history().single()) {
            action shouldBe PublicationAction.PUBLISH
            result shouldBe PublicationOutcome.SUCCESS
            actorId shouldBe 12L
            s3Key shouldBe key(2)
        }

        launch(version = 1) shouldBe BatchStatus.COMPLETED

        publication().activeVersionId shouldBe version(1).id
        history().map { it.action } shouldBe listOf(PublicationAction.ROLLBACK, PublicationAction.PUBLISH)
        history().first().actorId shouldBe null
    }

    @Test
    fun `prefix 를 바꾸면 다음 발행부터 새 prefix 에 올린다`() {
        launch(version = 1) shouldBe BatchStatus.COMPLETED
        publicationRepository.save(publication().apply { updateSettings("dict/v2", null, null) })

        launch(version = 1) shouldBe BatchStatus.COMPLETED

        storage.objects.keys shouldBe setOf(key(1), key(1, "dict/v2"))
        version(1).s3Key shouldBe key(1, "dict/v2")
    }

    @Test
    fun `업로드에 실패하면 잡은 실패하고 FAILURE 이력은 남으며 활성 버전은 그대로다`() {
        launch(version = 1) shouldBe BatchStatus.COMPLETED
        storage.failure = IllegalStateException("S3 down")

        launch(version = 2) shouldBe BatchStatus.FAILED

        publication().activeVersionId shouldBe version(1).id
        version(2).s3Key shouldBe null
        with(history().first()) {
            result shouldBe PublicationOutcome.FAILURE
            message shouldBe "S3 down"
            s3Key shouldBe key(2)
        }
    }

    @Test
    fun `없는 버전이면 잡이 실패하고 이력을 남기지 않는다`() {
        launch(version = 99) shouldBe BatchStatus.FAILED

        history() shouldBe emptyList()
    }

    @Test
    fun `버전 없이 돌리면 스케줄이 켜져 있고 주기가 된 경우에만 활성 버전을 S3 와 맞춘다`() {
        val resetLastScheduled = {
            publicationRepository.save(publication().apply { lastScheduledAt = null })
        }
        launch(version = 1) shouldBe BatchStatus.COMPLETED

        // 스케줄이 꺼져 있으면 보지 않는다
        storage.objects.clear()
        launch() shouldBe BatchStatus.COMPLETED
        storage.objects.keys shouldBe emptySet()

        publicationRepository.save(publication().apply { updateSettings(null, true, 1440) })
        launch() shouldBe BatchStatus.COMPLETED
        storage.objects.getValue(key(1)).sha256 shouldBe version(1).checksum
        with(history().first()) {
            action shouldBe PublicationAction.SCHEDULED
            result shouldBe PublicationOutcome.SUCCESS
            actorId shouldBe null
        }
        // 파드 기동이 늦어도 다음 예약 실행을 건너뛰지 않게 시 단위로 남긴다
        val scheduledAt: LocalDateTime = publication().lastScheduledAt.shouldNotBeNull()
        scheduledAt shouldBe scheduledAt.truncatedTo(ChronoUnit.HOURS)

        // 주기(1440분)가 되지 않았으면 다시 보지 않는다
        storage.objects.clear()
        launch() shouldBe BatchStatus.COMPLETED
        storage.objects.keys shouldBe emptySet()

        // 같은 내용이 있으면 이력을 남기지 않는다
        launch(version = 1) shouldBe BatchStatus.COMPLETED
        resetLastScheduled()
        launch() shouldBe BatchStatus.COMPLETED
        history().size shouldBe 3

        // 내용이 달라 다시 올리다 실패하면 FAILURE 이력을 남기고 잡이 실패한다
        storage.put(key(1), ByteArray(0), "application/json", "other")
        storage.failure = IllegalStateException("S3 down")
        resetLastScheduled()
        launch() shouldBe BatchStatus.FAILED
        with(history().first()) {
            action shouldBe PublicationAction.SCHEDULED
            result shouldBe PublicationOutcome.FAILURE
        }

        // HEAD 가 404 말고 다른 이유로 실패하면 올리지 않고 이력 없이 잡이 실패한다
        storage.clear()
        storage.headFailure = IllegalStateException("403 Forbidden")
        resetLastScheduled()
        launch() shouldBe BatchStatus.FAILED
        storage.objects.keys shouldBe emptySet()
        history().size shouldBe 4
    }
}
