package com.neki.domain.media.models

import com.neki.core.domain.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

/**
 * fileName       : Media
 * author         : koo
 * date           : 2026. 1. 2.
 * description    : 미디어 파일 엔티티. fileId로 접근
 * - storage_key 는 소유자별로 여러 행이 공유할 수 있다 (공유받은 사진 저장, V54). 소유자별 UPLOADED 행은 최대 1개다.
 * - 행을 삭제해도 status 만 DELETED 로 바뀌고 S3 객체는 남는다.
 * - S3 객체를 물리 삭제하려면 지우려는 행을 제외하고 같은 storage_key 를 쓰는 status <> DELETED 행이 0개인지 먼저 확인해야 한다.
 * - 나중에 photo 가 storage_key 를 직접 가지면 같은 규칙을 photo 행 기준으로 적용한다.
 */
@Entity
@Table(name = "TB_MEDIA")
class Media(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "storage_key", nullable = false, length = 255)
    val storageKey: String,

    @Column(name = "owner_id", nullable = false)
    val ownerId: Long,

    @Column(name = "media_type", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    val mediaType: MediaType,

    @Column(name = "status", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    var status: MediaStatus = MediaStatus.INITIATED,

    @Column(name = "content_type", nullable = true, length = 100)
    val contentType: String,

    @Column(name = "width", nullable = true)
    val width: Int? = null,

    @Column(name = "height", nullable = true)
    val height: Int? = null,

    @Column(name = "size", nullable = true)
    val size: Long? = null,

    @Column(name = "admin_managed", nullable = false)
    val adminManaged: Boolean = false,
) : BaseTimeEntity() {

    fun markAsUploaded() {
        this.status = MediaStatus.UPLOADED
    }

    fun markAsFailed() {
        this.status = MediaStatus.FAILED
    }

    fun markAsDeleteRequested() {
        this.status = MediaStatus.DELETE_REQUESTED
    }

    fun markAsDeleted() {
        this.status = MediaStatus.DELETED
    }

    fun markAsInitiated() {
        this.status = MediaStatus.INITIATED
    }

    fun isUploaded(): Boolean = status == MediaStatus.UPLOADED

    fun confirmUpload(storageExists: Boolean): UploadConfirmStatus = when {
        isUploaded() -> UploadConfirmStatus.CONFIRMED
        storageExists -> {
            markAsUploaded()
            UploadConfirmStatus.CONFIRMED
        }
        else -> UploadConfirmStatus.NOT_UPLOADED
    }

    companion object {
        /** 공유받은 사진 저장용. 원본과 같은 storage_key 를 받은 사람 소유 UPLOADED 로 만든다 (S3 재업로드 없음) */
        fun sharedCopy(source: Media, ownerId: Long): Media = Media(
            storageKey = source.storageKey,
            ownerId = ownerId,
            mediaType = source.mediaType,
            status = MediaStatus.UPLOADED,
            contentType = source.contentType,
            width = source.width,
            height = source.height,
            size = source.size,
            adminManaged = false,
        )
    }
}

enum class MediaStatus {
    INITIATED, // ticket 발급됨(업로드 시작 전)
    UPLOADED, // 업로드 완료 콜백/완료 API 호출됨
    FAILED, // 실패
    DELETE_REQUESTED, // 삭제 요청됨
    DELETED, // 삭제 완료
}
