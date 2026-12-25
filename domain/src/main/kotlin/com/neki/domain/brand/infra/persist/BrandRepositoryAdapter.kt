package com.neki.domain.brand.infra.persist

import com.neki.domain.brand.dto.BrandQuery
import com.neki.domain.brand.infra.persist.jpa.BrandQueryRepository
import com.neki.domain.brand.infra.persist.jpa.JpaBrandRepository
import com.neki.domain.brand.models.Brand
import com.neki.domain.brand.repository.BrandRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

/**
 * fileName       : BrandRepositoryAdapter
 * author         : darren
 * date           : 2026. 1. 16. 11:32
 * description    :
 */
@Repository
class BrandRepositoryAdapter(
    private val jpaRepository: JpaBrandRepository,
    private val queryRepository: BrandQueryRepository,
) : BrandRepository {
    override fun save(brand: Brand): Brand = jpaRepository.save(brand)

    override fun findById(id: Long): Brand? = jpaRepository.findByIdOrNull(id)

    override fun existsByName(name: String): Boolean = jpaRepository.existsByName(name)

    override fun existsByCode(code: String): Boolean = jpaRepository.existsByCode(code)

    override fun getBrand(code: String): Brand? = jpaRepository.findByCode(code)

    override fun findAll(): List<Brand> = jpaRepository.findAllByOrderByIdAsc()

    override fun findVisibleIds(ids: List<Long>?): List<Long> = when {
        ids == null -> jpaRepository.findVisibleIds()
        ids.isEmpty() -> emptyList()
        else -> jpaRepository.findVisibleIdsByIdIn(ids)
    }

    override fun findAll(query: BrandQuery.GetBrands): List<Brand> = queryRepository.findAll(query)

    override fun count(query: BrandQuery.GetBrands): Long = queryRepository.count(query)

    override fun findByKeyword(query: BrandQuery.SearchBrands): List<Brand> = queryRepository.findByKeyword(query)

    override fun countByKeyword(query: BrandQuery.SearchBrands): Long = queryRepository.countByKeyword(query)
}
