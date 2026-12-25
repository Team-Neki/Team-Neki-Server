package com.neki.domain.media.models

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityListeners
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.DynamicUpdate
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * fileName       : ShareLink
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : 사진(media) 공유 링크. 공유 URL 에는 object key 대신 token 만 노출한다.
 * - token unique 는 V52 의 unique index 로만 건다. 엔티티에 unique = true 를 두지 않는다.
 * - soft delete 하지 않는다. deleted_at·updated_at 컬럼이 없고 created_at 만 둔다.
 * - 공유 대상은 storage_key 다(V52). media 테이블을 걷어낼 계획이라 media_id 를 쓰지 않는다.
 *   사진을 지우면 media 가 DELETED 가 되어 조회 시 410 으로 걸러진다.
 */
@Entity
@EntityListeners(AuditingEntityListener::class)
@DynamicUpdate
@Table(name = "TB_SHARE_LINK")
class ShareLink(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "token", nullable = false, length = 64, updatable = false)
    val token: String,

    @Column(name = "user_id", nullable = false, updatable = false)
    val userId: Long,

    @Column(name = "storage_key", nullable = false, length = 255, updatable = false)
    val storageKey: String,

    @Column(name = "expires_at", nullable = false)
    var expiresAt: LocalDateTime,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null,
) {

    fun isExpired(now: LocalDateTime): Boolean = !now.isBefore(expiresAt)

    fun remaining(now: LocalDateTime): Duration =
        if (isExpired(now)) Duration.ZERO else Duration.between(now, expiresAt)

    /** 재발급 요청 시점부터 validFor 만큼 만료를 다시 잡는다. 토큰은 그대로 둔다 */
    fun renew(now: LocalDateTime, validFor: Duration) {
        expiresAt = expiresAtFrom(now, validFor)
    }

    companion object {
        fun issue(token: String, userId: Long, storageKey: String, now: LocalDateTime, validFor: Duration): ShareLink =
            ShareLink(
                token = token,
                userId = userId,
                storageKey = storageKey,
                expiresAt = expiresAtFrom(now, validFor),
            )

        /** expiresAt 은 초 단위로 자른다. X-Share-Expires-At 헤더 포맷과 DB/메모리 값을 맞추기 위함 */
        private fun expiresAtFrom(now: LocalDateTime, validFor: Duration): LocalDateTime =
            now.plus(validFor).truncatedTo(ChronoUnit.SECONDS)
    }
}
