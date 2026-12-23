package com.neki.domain.dictionary.repository

import com.neki.domain.dictionary.dto.DictionaryQuery
import com.neki.domain.dictionary.models.DictionaryCategory
import com.neki.domain.dictionary.models.DictionaryTerm

/**
 * 저장 메서드는 바로 flush 한다. UNIQUE 위반을 호출한 서비스 안에서 잡아 충돌 코드로 바꾸기 위해서다.
 */
interface DictionaryRepository {
    // id 오름차순
    fun findAllCategories(): List<DictionaryCategory>

    fun findCategory(id: Long): DictionaryCategory?

    fun saveCategory(category: DictionaryCategory): DictionaryCategory

    fun deleteCategory(category: DictionaryCategory)

    // categoryId -> 키워드 수. 키워드가 없는 카테고리는 빠진다
    fun countKeywordsByCategory(): Map<Long, Long>

    fun existsTermInCategory(categoryId: Long): Boolean

    // 키워드 행만 찾는다. 변형어 id 면 null
    fun findKeyword(id: Long): DictionaryTerm?

    fun findKeywords(query: DictionaryQuery.GetKeywords): List<DictionaryTerm>

    fun countKeywords(query: DictionaryQuery.GetKeywords): Long

    fun findVariants(keywordIds: Collection<Long>): List<DictionaryTerm>

    // id 오름차순
    fun findAllTerms(): List<DictionaryTerm>

    fun saveTerms(terms: List<DictionaryTerm>): List<DictionaryTerm>

    fun deleteVariants(keywordId: Long)

    fun deleteKeyword(keyword: DictionaryTerm)
}
