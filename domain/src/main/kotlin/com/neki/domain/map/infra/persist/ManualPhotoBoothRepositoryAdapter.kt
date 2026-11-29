package com.neki.domain.map.infra.persist

import com.neki.domain.map.dto.ManualPhotoBoothQuery
import com.neki.domain.map.infra.persist.jpa.JpaManualPhotoBoothRepository
import com.neki.domain.map.infra.persist.jpa.ManualPhotoBoothQueryRepository
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.map.repository.ManualPhotoBoothRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class ManualPhotoBoothRepositoryAdapter(
    private val jpaRepository: JpaManualPhotoBoothRepository,
    private val queryRepository: ManualPhotoBoothQueryRepository,
) : ManualPhotoBoothRepository {

    override fun save(manualPhotoBooth: ManualPhotoBooth): ManualPhotoBooth = jpaRepository.save(manualPhotoBooth)

    override fun findById(id: Long): ManualPhotoBooth? = jpaRepository.findByIdOrNull(id)

    override fun findAll(query: ManualPhotoBoothQuery.GetManualPhotoBooths): List<ManualPhotoBooth> =
        queryRepository.findAll(query)

    override fun count(query: ManualPhotoBoothQuery.GetManualPhotoBooths): Long = queryRepository.count(query)
}
