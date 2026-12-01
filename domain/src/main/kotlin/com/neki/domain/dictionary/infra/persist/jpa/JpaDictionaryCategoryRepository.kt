package com.neki.domain.dictionary.infra.persist.jpa

import com.neki.domain.dictionary.models.DictionaryCategory
import org.springframework.data.jpa.repository.JpaRepository

interface JpaDictionaryCategoryRepository : JpaRepository<DictionaryCategory, Long>
