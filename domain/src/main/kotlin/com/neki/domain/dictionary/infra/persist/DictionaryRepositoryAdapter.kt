package com.neki.domain.dictionary.infra.persist

import com.neki.domain.dictionary.dto.DictionaryQuery
import com.neki.domain.dictionary.infra.persist.jpa.DictionaryQueryRepository
import com.neki.domain.dictionary.infra.persist.jpa.JpaDictionaryCategoryRepository
import com.neki.domain.dictionary.infra.persist.jpa.JpaDictionaryTermRepository
import com.neki.domain.dictionary.models.DictionaryCategory
import com.neki.domain.dictionary.models.DictionaryTerm
import com.neki.domain.dictionary.models.DictionaryTermType
import com.neki.domain.dictionary.repository.DictionaryRepository
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class DictionaryRepositoryAdapter(
    private val categoryRepository: JpaDictionaryCategoryRepository,
    private val termRepository: JpaDictionaryTermRepository,
    private val queryRepository: DictionaryQueryRepository,
) : DictionaryRepository {

    override fun findAllCategories(): List<DictionaryCategory> = categoryRepository.findAll(Sort.by("id"))

    override fun findCategory(id: Long): DictionaryCategory? = categoryRepository.findByIdOrNull(id)

    override fun saveCategory(category: DictionaryCategory): DictionaryCategory =
        categoryRepository.saveAndFlush(category)

    override fun deleteCategory(category: DictionaryCategory) = categoryRepository.delete(category)

    override fun countKeywordsByCategory(): Map<Long, Long> = queryRepository.countKeywordsByCategory()

    override fun existsTermInCategory(categoryId: Long): Boolean = termRepository.existsByCategoryId(categoryId)

    override fun findKeyword(id: Long): DictionaryTerm? =
        termRepository.findByIdOrNull(id)?.takeIf { it.termType == DictionaryTermType.KEYWORD }

    override fun findKeywords(query: DictionaryQuery.GetKeywords): List<DictionaryTerm> =
        queryRepository.findKeywords(query)

    override fun countKeywords(query: DictionaryQuery.GetKeywords): Long = queryRepository.countKeywords(query)

    override fun findVariants(keywordIds: Collection<Long>): List<DictionaryTerm> =
        if (keywordIds.isEmpty()) emptyList() else termRepository.findAllByKeywordIdInOrderByIdAsc(keywordIds)

    override fun findAllTerms(): List<DictionaryTerm> = termRepository.findAll(Sort.by("id"))

    override fun saveTerms(terms: List<DictionaryTerm>): List<DictionaryTerm> = termRepository.saveAllAndFlush(terms)

    override fun deleteVariants(keywordId: Long) {
        termRepository.deleteVariants(keywordId)
    }

    // 운영 DB 는 FK ON DELETE CASCADE 로도 지우지만, FK 가 없는 H2 테스트 스키마와 결과를 맞추려고 변형어를 먼저 지운다.
    // 버전 충돌을 서비스 안에서 잡도록 바로 flush 한다
    override fun deleteKeyword(keyword: DictionaryTerm) {
        termRepository.deleteVariants(keyword.id!!)
        termRepository.delete(keyword)
        termRepository.flush()
    }
}
