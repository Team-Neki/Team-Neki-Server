package com.neki.domain.publication.service

import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.CountedPage
import com.neki.core.exception.BusinessException
import com.neki.domain.publication.dto.PublicationCommand
import com.neki.domain.publication.dto.PublicationQuery
import com.neki.domain.publication.external.PublicationStorage
import com.neki.domain.publication.models.Publication
import com.neki.domain.publication.models.PublicationAction
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.publication.models.PublicationHistory
import com.neki.domain.publication.models.PublicationOutcome
import com.neki.domain.publication.models.PublicationVersion
import com.neki.domain.publication.repository.PublicationRepository
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.time.LocalDateTime

/**
 * 기능 공통 버전 발행. 본문(content)은 기능마다 호출하는 쪽이 만들고 여기서는 버전·S3 업로드·활성 버전·이력만 다룬다.
 * apps:admin 만 쓰므로 @Component 를 붙이지 않고 admin 의 DomainServiceConfig 가 빈으로 등록한다.
 */
class PublicationService(
    private val publicationRepository: PublicationRepository,
    private val publicationStorage: PublicationStorage,
) {
    private val log: Logger = LoggerFactory.getLogger(javaClass)

    fun getPublication(feature: PublicationFeature): Publication =
        publicationRepository.findByFeature(feature) ?: throw BusinessException(ResultCode.NOT_FOUND)

    fun findVersion(id: Long?): PublicationVersion? = id?.let { publicationRepository.findVersion(it) }

    fun updateSettings(command: PublicationCommand.UpdateSettings): Publication {
        val interval: Int? = command.scheduleIntervalMinutes
        if (interval != null && interval !in SCHEDULE_INTERVAL_MINUTES) {
            throw BusinessException(ResultCode.INVALID_PARAMETER)
        }
        // 발행과 같은 행 락으로 줄 세운다. 락 없이 읽으면 진행 중인 발행이 바꾼 활성 버전을 이전 값으로 덮어쓴다
        val publication: Publication = lock(command.feature)
        publication.updateSettings(command.s3Prefix?.let { validPrefix(it) }, command.scheduleEnabled, interval)
        return publication
    }

    fun getVersions(query: PublicationQuery.GetVersions): CountedPage<PublicationVersion> =
        publicationRepository.findVersions(query)

    fun getHistory(query: PublicationQuery.GetHistory): CountedPage<PublicationHistory> =
        publicationRepository.findHistory(query)

    fun getVersionNumbers(versionIds: Collection<Long>): Map<Long, Int> =
        publicationRepository.findVersionNumbers(versionIds)

    /**
     * 본문에 버전 번호가 들어가므로 번호를 정한 뒤 content 로 본문을 만든다.
     * 발행 설정 행 락으로 같은 기능의 번호 매기기를 줄 세운다. UNIQUE(feature, version) 는 그 뒤의 안전망이다.
     */
    fun createVersion(
        command: PublicationCommand.CreateVersion,
        content: (version: Int) -> String,
    ): PublicationVersion {
        val note: String? = command.note?.trim()?.ifEmpty { null }
        if (note != null && note.length > MAX_NOTE_LENGTH) throw BusinessException(ResultCode.INVALID_PARAMETER)
        lock(command.feature)
        val version: Int = publicationRepository.findMaxVersion(command.feature) + 1
        return publicationRepository.saveVersion(
            PublicationVersion.of(command.feature, version, content(version), note, command.createdBy),
        )
    }

    /**
     * 활성 버전보다 낮은 버전이면 ROLLBACK, 그 밖(활성 버전 재발행 포함)은 PUBLISH 다.
     * 업로드에 실패해도 던지지 않고 FAILURE 이력을 돌려준다. 호출하는 쪽이 이력을 커밋한 뒤 실패 응답을 낸다.
     */
    fun publish(command: PublicationCommand.Publish): PublicationHistory {
        val publication: Publication = lock(command.feature)
        val target: PublicationVersion = publicationRepository.findVersion(command.feature, command.version)
            ?: throw BusinessException(ResultCode.NOT_FOUND)
        val activeVersion: Int? = findVersion(publication.activeVersionId)?.version
        val rollback: Boolean = activeVersion != null && target.version < activeVersion
        return upload(
            publication,
            target,
            if (rollback) PublicationAction.ROLLBACK else PublicationAction.PUBLISH,
            command.actorId,
        )
    }

    /**
     * 스케줄 실행. 주기가 된 기능의 활성 버전이 지금 prefix 아래에 같은 sha256 으로 있으면 이력 없이 넘어가고,
     * 없거나 다르면 다시 올려 SCHEDULED 이력을 남긴다. 확인 시각은 항상 갱신한다. 이력을 남기지 않았으면 null.
     */
    fun reconcile(feature: PublicationFeature, now: LocalDateTime): PublicationHistory? {
        val publication: Publication = publicationRepository.findByFeatureForUpdate(feature) ?: return null
        // 락을 잡은 뒤 다시 본다. 겹쳐 돈 다른 실행이 먼저 처리했으면 넘어간다
        if (!publication.isDue(now)) return null
        publication.markScheduled(now)
        val active: PublicationVersion = findVersion(publication.activeVersionId) ?: return null
        // HEAD 가 404 말고 다른 이유(403 권한 등)로 실패하면 S3 상태를 모르므로 올리지 않고 넘어간다.
        // 이력은 남기지 않는다. 남기면 권한 문제가 풀릴 때까지 주기마다 쌓여 수동 발행·롤백 이력이 묻힌다
        val key: String = publication.objectKey(active.version)
        val stored: String? = try {
            publicationStorage.headSha256(key)
        } catch (e: Exception) {
            log.error("[PUBLICATION] head failed, skip reconcile feature={} key={}", feature, key, e)
            return null
        }
        if (stored == active.checksum) return null
        return upload(publication, active, PublicationAction.SCHEDULED, actorId = null)
    }

    /**
     * 업로드에 성공한 뒤에만 활성 버전과 버전의 s3Key 를 바꾼다.
     * ponytail: S3 호출 동안 발행 설정 행 락과 DB 커넥션을 잡는다. 관리자 수동 발행과 분 단위 스케줄뿐이라 감수한다.
     */
    private fun upload(
        publication: Publication,
        version: PublicationVersion,
        action: PublicationAction,
        actorId: Long?,
    ): PublicationHistory {
        val key: String = publication.objectKey(version.version)
        val error: Exception? = try {
            publicationStorage.put(key, version.bytes, CONTENT_TYPE, version.checksum)
            null
        } catch (e: Exception) {
            log.warn("[PUBLICATION] upload failed feature={} key={} action={}", publication.feature, key, action, e)
            e
        }
        if (error == null) {
            version.uploadedTo(key)
            publication.activate(version.id!!)
        }
        return publicationRepository.saveHistory(
            PublicationHistory(
                feature = publication.feature,
                versionId = version.id!!,
                action = action,
                result = if (error == null) PublicationOutcome.SUCCESS else PublicationOutcome.FAILURE,
                message = error?.let { (it.message ?: it.javaClass.simpleName).take(MAX_MESSAGE_LENGTH) },
                actorId = actorId,
                s3Key = key,
            ),
        )
    }

    private fun lock(feature: PublicationFeature): Publication =
        publicationRepository.findByFeatureForUpdate(feature) ?: throw BusinessException(ResultCode.NOT_FOUND)

    // 앞뒤 공백과 끝 슬래시를 지운다. e.g. " search/dictionary/ " -> "search/dictionary"
    private fun validPrefix(raw: String): String = raw.trim().trimEnd('/').also {
        if (!PREFIX.matches(it) || "//" in it) throw BusinessException(ResultCode.INVALID_PARAMETER)
    }

    companion object {
        private const val CONTENT_TYPE = "application/json; charset=utf-8"
        private val PREFIX = Regex("[A-Za-z0-9][A-Za-z0-9/_.-]{0,199}")
        private val SCHEDULE_INTERVAL_MINUTES = 1..1440
        private const val MAX_NOTE_LENGTH = 255
        private const val MAX_MESSAGE_LENGTH = 500
    }
}
