package com.neki.domain.publication.models

import com.neki.core.domain.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.security.MessageDigest
import java.util.HexFormat

/**
 * 발행 본문의 불변 스냅샷 (V54). 만든 뒤에는 마지막 업로드 키(s3Key) 말고 바뀌지 않는다.
 * ponytail: 목록 조회도 content 를 함께 읽는다. 본문이 MB 단위로 커지면 content 를 뺀 projection 으로 바꾼다.
 */
@Entity
@Table(
    name = "TB_PUBLICATION_VERSION",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_publication_version_feature_version", columnNames = ["feature", "version"]),
    ],
)
class PublicationVersion(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "feature", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    val feature: PublicationFeature,

    @Column(name = "version", nullable = false)
    val version: Int,

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    val content: String,

    // content UTF-8 바이트의 sha256 hex. S3 객체의 sha256 메타데이터와 비교한다
    @Column(name = "checksum", nullable = false, length = 64)
    val checksum: String,

    @Column(name = "size_bytes", nullable = false)
    val sizeBytes: Long,

    @Column(name = "note", nullable = true, length = 255)
    val note: String?,

    // 만든 관리자 TB_USERS.id
    @Column(name = "created_by", nullable = true)
    val createdBy: Long?,

    @Column(name = "s3_key", nullable = true, length = 300)
    var s3Key: String? = null,
) : BaseTimeEntity() {

    val bytes: ByteArray
        get() = content.toByteArray(Charsets.UTF_8)

    fun uploadedTo(key: String) {
        s3Key = key
    }

    companion object {
        fun of(
            feature: PublicationFeature,
            version: Int,
            content: String,
            note: String?,
            createdBy: Long?,
        ): PublicationVersion {
            val bytes: ByteArray = content.toByteArray(Charsets.UTF_8)
            return PublicationVersion(
                feature = feature,
                version = version,
                content = content,
                checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
                sizeBytes = bytes.size.toLong(),
                note = note,
                createdBy = createdBy,
            )
        }
    }
}
