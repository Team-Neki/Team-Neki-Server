package com.neki.admin.map.infra.persist.jpa

import com.neki.domain.map.models.ManualPhotoBooth
import org.springframework.data.jpa.repository.JpaRepository

interface JpaManualPhotoBoothRepository : JpaRepository<ManualPhotoBooth, Long>
