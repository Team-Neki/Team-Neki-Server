package com.neki.domain.map.infra.persist.jpa

import com.neki.domain.map.models.Brand
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

/**
 * fileName       : JpaBrandRepository
 * author         : darren
 * date           : 2026. 01. 13.
 * description    : Brand JPA Repository
 */
interface JpaBrandRepository : JpaRepository<Brand, Long> {
    fun findByIdAndDeletedAtIsNull(id: Long): Brand?

    fun findAllByDeletedAtIsNullOrderByIdAsc(): List<Brand>

    @Query("select b.id from Brand b where b.exposeToMap = true and b.deletedAt is null")
    fun findVisibleIds(): List<Long>

    @Query("select b.id from Brand b where b.exposeToMap = true and b.deletedAt is null and b.id in :ids")
    fun findVisibleIdsByIdIn(@Param("ids") ids: List<Long>): List<Long>

    fun findByCodeAndDeletedAtIsNull(code: String): Brand?

    fun existsByNameAndDeletedAtIsNull(name: String): Boolean

    fun existsByCodeAndDeletedAtIsNull(code: String): Boolean
}
