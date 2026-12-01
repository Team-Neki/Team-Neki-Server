package com.neki.admin.publication.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.admin.publication.application.dto.AdminPublicationResult
import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.CountedPage
import com.neki.core.exception.BusinessException
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.dictionary.service.DictionaryService
import com.neki.domain.publication.dto.PublicationCommand
import com.neki.domain.publication.dto.PublicationQuery
import com.neki.domain.publication.models.Publication
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationHistory
import com.neki.domain.publication.models.PublicationOutcome
import com.neki.domain.publication.models.PublicationVersion
import com.neki.domain.publication.service.PublicationService
import com.neki.domain.user.dto.UserQuery
import com.neki.domain.user.service.AdminAccountService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * 기능 공통 발행. 기능별 본문은 [snapshot] 이 만들고(지금은 사전뿐), 버전·업로드·이력은 PublicationService 가 맡는다.
 */
@Service
class AdminPublicationFacade(
    private val publicationService: PublicationService,
    private val dictionaryService: DictionaryService,
    private val adminAccountService: AdminAccountService,
    private val transactionRunner: TransactionRunner,
) {

    @Transactional(readOnly = true)
    fun getPublication(feature: PublicationFeature): AdminPublicationResult.PublicationInfo =
        publicationInfo(publicationService.getPublication(feature))

    @Transactional
    fun updateSettings(command: PublicationCommand.UpdateSettings): AdminPublicationResult.PublicationInfo =
        publicationInfo(publicationService.updateSettings(command))

    @Transactional(readOnly = true)
    fun getVersions(query: PublicationQuery.GetVersions): AdminPublicationResult.GetVersions {
        val activeVersionId: Long? = publicationService.getPublication(query.feature).activeVersionId
        val page: CountedPage<PublicationVersion> = publicationService.getVersions(query)
        val emails: Map<Long, String> = emailsOf(page.items.mapNotNull { it.createdBy })
        return AdminPublicationResult.GetVersions(
            page.totalCount,
            page.totalPages,
            page.items.map { versionInfo(it, activeVersionId, emails) },
        )
    }

    // 새 버전은 아직 발행 전이라 활성이 아니다
    @Transactional
    fun createVersion(command: PublicationCommand.CreateVersion): AdminPublicationResult.VersionInfo {
        val version: PublicationVersion = publicationService.createVersion(command) { snapshot(command.feature, it) }
        return versionInfo(version, activeVersionId = null, emails = emailsOf(listOf(command.createdBy)))
    }

    // 업로드 실패 이력은 요청이 실패해도 남아야 하므로, 이력을 커밋한 뒤 트랜잭션 밖에서 실패를 던진다
    fun publish(command: PublicationCommand.Publish): AdminPublicationResult.PublicationInfo {
        val history: PublicationHistory = transactionRunner.run { publicationService.publish(command) }
        if (history.result == PublicationOutcome.FAILURE) throw BusinessException(ResultCode.PUBLICATION_UPLOAD_FAILED)
        return transactionRunner.readOnly { publicationInfo(publicationService.getPublication(command.feature)) }
    }

    @Transactional(readOnly = true)
    fun getHistory(query: PublicationQuery.GetHistory): AdminPublicationResult.GetHistory {
        val page: CountedPage<PublicationHistory> = publicationService.getHistory(query)
        val versions: Map<Long, Int> = publicationService.getVersionNumbers(page.items.map { it.versionId })
        val emails: Map<Long, String> = emailsOf(page.items.mapNotNull { it.actorId })
        return AdminPublicationResult.GetHistory(
            page.totalCount,
            page.totalPages,
            page.items.map {
                AdminPublicationResult.HistoryInfo(
                    id = it.id!!,
                    action = it.action,
                    version = versions.getValue(it.versionId),
                    result = it.result,
                    message = it.message,
                    actor = it.actorId?.let { actorId -> emails[actorId] },
                    s3Key = it.s3Key,
                    createdAt = it.createdAt!!,
                )
            },
        )
    }

    // 스케줄러가 기능마다 부른다
    @Transactional
    fun reconcile(feature: PublicationFeature, now: LocalDateTime) {
        publicationService.reconcile(feature, now)
    }

    /**
     * 같은 내용이면 createdAt 말고는 같은 문자열이 나오도록 키 순서와 목록 순서를 고정한다.
     * 카테고리 id 오름차순, 키워드 글자 오름차순, 변형어 등록순.
     */
    private fun snapshot(feature: PublicationFeature, version: Int): String = when (feature) {
        PublicationFeature.DICTIONARY -> SNAPSHOT_MAPPER.writeValueAsString(
            mapOf(
                "feature" to feature.name,
                "version" to version,
                "createdAt" to OffsetDateTime.now(SEOUL).truncatedTo(ChronoUnit.SECONDS)
                    .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                "categories" to dictionaryService.getSnapshot().map { (category, keywords) ->
                    mapOf(
                        "id" to category.id,
                        "name" to category.name,
                        "keywords" to keywords.map {
                            mapOf(
                                "keyword" to it.keyword,
                                "synonyms" to it.synonyms,
                                "typos" to it.typos,
                                "abbreviations" to it.abbreviations,
                            )
                        },
                    )
                },
            ),
        )
    }

    private fun publicationInfo(publication: Publication): AdminPublicationResult.PublicationInfo {
        val active: PublicationVersion? = publicationService.findVersion(publication.activeVersionId)
        return AdminPublicationResult.PublicationInfo(
            feature = publication.feature,
            s3Prefix = publication.s3Prefix,
            scheduleEnabled = publication.scheduleEnabled,
            scheduleIntervalMinutes = publication.scheduleIntervalMinutes,
            activeVersion = active?.let {
                versionInfo(it, publication.activeVersionId, emailsOf(listOfNotNull(it.createdBy)))
            },
            lastScheduledAt = publication.lastScheduledAt,
        )
    }

    private fun versionInfo(version: PublicationVersion, activeVersionId: Long?, emails: Map<Long, String>) =
        AdminPublicationResult.VersionInfo(
            id = version.id!!,
            version = version.version,
            checksum = version.checksum,
            sizeBytes = version.sizeBytes,
            note = version.note,
            createdBy = version.createdBy?.let { emails[it] },
            createdAt = version.createdAt!!,
            active = version.id == activeVersionId,
            s3Key = version.s3Key,
        )

    // ponytail: 관리자 수가 적어 id 마다 조회한다. 관리자가 많아지면 UserRepository 에 일괄 조회를 둔다
    private fun emailsOf(userIds: Collection<Long>): Map<Long, String> = userIds.toSet().mapNotNull { id ->
        adminAccountService.findActiveAdminAccount(UserQuery.GetActiveAdminAccount(id))?.email?.let { id to it }
    }.toMap()

    companion object {
        // 앱 ObjectMapper 설정(e.g. null 생략, 이름 규칙)이 바뀌어도 발행 본문 형식이 따라 바뀌지 않게 따로 둔다
        private val SNAPSHOT_MAPPER = ObjectMapper()
        private val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
    }
}
