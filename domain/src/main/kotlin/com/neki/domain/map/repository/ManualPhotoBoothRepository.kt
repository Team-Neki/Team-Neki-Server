package com.neki.domain.map.repository

import com.neki.domain.map.dto.ManualPhotoBoothQuery
import com.neki.domain.map.models.ManualPhotoBooth

interface ManualPhotoBoothRepository {
    fun save(manualPhotoBooth: ManualPhotoBooth): ManualPhotoBooth

    fun findById(id: Long): ManualPhotoBooth?

    fun findAll(query: ManualPhotoBoothQuery.GetManualPhotoBooths): List<ManualPhotoBooth>

    fun count(query: ManualPhotoBoothQuery.GetManualPhotoBooths): Long
}
