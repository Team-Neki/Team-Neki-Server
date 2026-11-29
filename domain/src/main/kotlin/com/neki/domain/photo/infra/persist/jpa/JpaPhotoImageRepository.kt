package com.neki.domain.photo.infra.persist.jpa

import com.neki.domain.photo.models.PhotoImage
import org.springframework.data.jpa.repository.JpaRepository

/**
 * fileName       : JpaPhotoImageRepository
 * author         : koo
 * date           : 2026. 1. 2. 오후 8:25
 * description    : photo image jpa repository
 */
interface JpaPhotoImageRepository : JpaRepository<PhotoImage, Long> {

    fun findByUserIdAndIdAndDeletedAtIsNull(userId: Long, id: Long): PhotoImage?

    fun findAllByUserIdAndIdInAndDeletedAtIsNull(userId: Long, ids: List<Long>): List<PhotoImage>

    fun existsByUserIdAndIdAndDeletedAtIsNull(userId: Long, photoId: Long): Boolean
}
