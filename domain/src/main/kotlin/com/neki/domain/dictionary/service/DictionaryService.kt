package com.neki.domain.dictionary.service

import com.neki.core.code.ResultCode
import com.neki.core.domain.vo.CountedPage
import com.neki.core.exception.BusinessException
import com.neki.domain.dictionary.dto.DictionaryBulkReport
import com.neki.domain.dictionary.dto.DictionaryCommand
import com.neki.domain.dictionary.dto.DictionaryQuery
import com.neki.domain.dictionary.models.DictionaryCategory
import com.neki.domain.dictionary.models.DictionaryKeyword
import com.neki.domain.dictionary.models.DictionaryTerm
import com.neki.domain.dictionary.models.DictionaryTermType
import com.neki.domain.dictionary.repository.DictionaryRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.OptimisticLockingFailureException

/**
 * 관리자 검색 사전. apps:admin 만 쓰므로 @Component 를 붙이지 않고 admin 의 DomainServiceConfig 가 빈으로 등록한다.
 * 입력은 앞뒤 공백만 지운다. 대소문자 통일·안쪽 공백 정리 같은 다른 정규화는 하지 않는다(관리자가 입력한 그대로 보여야 함).
 */
class DictionaryService(private val dictionaryRepository: DictionaryRepository) {

    fun getCategories(): List<DictionaryCategory> = dictionaryRepository.findAllCategories()

    fun countKeywordsByCategory(): Map<Long, Long> = dictionaryRepository.countKeywordsByCategory()

    // 이름 UNIQUE 위반(동시 등록 포함)을 409 로 바꾼다. 이름 말고는 걸릴 제약이 없다
    fun addCategory(command: DictionaryCommand.AddCategory): DictionaryCategory =
        conflictAs(ResultCode.CONFLICT_DICTIONARY_CATEGORY_NAME) {
            dictionaryRepository.saveCategory(DictionaryCategory(name = categoryName(command.name)))
        }

    fun renameCategory(command: DictionaryCommand.RenameCategory): DictionaryCategory {
        val category: DictionaryCategory = getCategory(command.categoryId)
        category.rename(categoryName(command.name))
        return conflictAs(ResultCode.CONFLICT_DICTIONARY_CATEGORY_NAME) { dictionaryRepository.saveCategory(category) }
    }

    fun deleteCategory(command: DictionaryCommand.DeleteCategory) {
        val category: DictionaryCategory = getCategory(command.categoryId)
        if (dictionaryRepository.existsTermInCategory(command.categoryId)) {
            throw BusinessException(ResultCode.DICTIONARY_CATEGORY_NOT_EMPTY)
        }
        dictionaryRepository.deleteCategory(category)
    }

    // 변형어는 페이지의 키워드 것을 한 번에 읽는다
    fun getKeywords(query: DictionaryQuery.GetKeywords): CountedPage<DictionaryKeyword> {
        getCategory(query.categoryId)
        val keywords: List<DictionaryTerm> = dictionaryRepository.findKeywords(query)
        val variants: Map<Long?, List<DictionaryTerm>> =
            dictionaryRepository.findVariants(keywords.map { it.id!! }).groupBy { it.keywordId }
        return CountedPage(
            items = keywords.map { DictionaryKeyword.of(it, variants[it.id].orEmpty()) },
            totalCount = dictionaryRepository.countKeywords(query),
            size = query.pagination.size,
        )
    }

    /**
     * 다른 키워드의 용어와 겹치면 UNIQUE(category_id, term) 위반을 409 로 바꾼다. 동시 등록도 같은 제약에 걸린다.
     * 카테고리 존재와 나머지 제약(길이·NOT NULL·용어 종류)은 앞에서 확인하므로 무결성 위반은 용어 충돌로 본다.
     */
    fun addKeyword(command: DictionaryCommand.AddKeyword): DictionaryKeyword {
        val terms: List<Pair<DictionaryTermType, String>> = trimmedTerms(command)
        getCategory(command.categoryId)
        return conflictAs(ResultCode.CONFLICT_DICTIONARY_TERM) {
            val keyword: DictionaryTerm =
                dictionaryRepository.saveTerms(listOf(DictionaryTerm.keyword(command.categoryId, terms.first().second)))
                    .single()
            DictionaryKeyword.of(keyword, saveVariants(keyword, terms))
        }
    }

    /**
     * 변형어를 먼저 지우고 키워드 글자를 바꾼 뒤 새 변형어를 넣는다. 이 순서라야 자기 용어를 그대로 두거나
     * 키워드·변형어 자리를 서로 바꿔도 UNIQUE 에 걸리지 않는다.
     * 같은 키워드를 동시에 고치면 키워드 행의 버전 검사로 나중 요청이 409 가 된다. rename 이 수정 시각을 바꾸므로
     * 변형어만 바뀐 수정도 키워드 UPDATE 가 나가 검사를 거친다.
     */
    fun updateKeyword(command: DictionaryCommand.UpdateKeyword): DictionaryKeyword {
        val terms: List<Pair<DictionaryTermType, String>> = trimmedTerms(command)
        val keyword: DictionaryTerm = getKeyword(command.keywordId)
        return modifiedConcurrently {
            conflictAs(ResultCode.CONFLICT_DICTIONARY_TERM) {
                dictionaryRepository.deleteVariants(command.keywordId)
                keyword.rename(terms.first().second)
                dictionaryRepository.saveTerms(listOf(keyword))
                DictionaryKeyword.of(keyword, saveVariants(keyword, terms))
            }
        }
    }

    fun deleteKeyword(command: DictionaryCommand.DeleteKeyword) {
        val keyword: DictionaryTerm = getKeyword(command.keywordId)
        modifiedConcurrently { dictionaryRepository.deleteKeyword(keyword) }
    }

    /**
     * 일괄 등록. 카테고리는 이름으로 찾고, 같은 카테고리에 같은 키워드가 있으면 그 키워드의 변형어를 통째로 바꾼다.
     * 한 행이라도 틀리면 아무것도 저장하지 않고 행별 오류를 돌려준다. 다른 키워드의 용어와 겹치면 오류다.
     * 같은 요청에서 그 다른 키워드도 함께 바꿔 겹침이 풀리는 경우까지 따지지는 않는다.
     * ponytail: 사전 전체 용어를 메모리에 올려 겹침을 본다 (getSnapshot 과 같은 한계).
     */
    fun bulkUpsertKeywords(command: DictionaryCommand.BulkUpsertKeywords): DictionaryBulkReport {
        if (command.rows.isEmpty() || command.rows.size > MAX_BULK_ROWS) {
            throw BusinessException(ResultCode.INVALID_PARAMETER)
        }
        val categoryIds: Map<String, Long> = dictionaryRepository.findAllCategories().associate { it.name to it.id!! }
        val existing: List<DictionaryTerm> = dictionaryRepository.findAllTerms()
        val keywords: Map<Pair<Long, String>, DictionaryTerm> = existing
            .filter { it.termType == DictionaryTermType.KEYWORD }
            .associateBy { it.categoryId to it.term }
        val keywordTerms: Map<Long, String> = keywords.values.associate { it.id!! to it.term }
        // (카테고리, 글자) -> 그 글자를 가진 키워드 id
        val owners: Map<Pair<Long, String>, Long> = existing.associate {
            (it.categoryId to it.term) to
                (it.keywordId ?: it.id!!)
        }
        val seen: MutableMap<Pair<Long, String>, Int> = mutableMapOf()
        val plans: MutableList<BulkPlan> = mutableListOf()
        val errors: MutableList<DictionaryBulkReport.RowError> = mutableListOf()

        command.rows.forEachIndexed { index, row ->
            val rowNo: Int = index + 1
            val categoryId: Long? = categoryIds[row.category.trim()]
            val terms: List<Pair<DictionaryTermType, String>> = trim(row)
            val target: DictionaryTerm? = categoryId?.let { keywords[it to terms.first().second] }
            val error: String? = if (categoryId == null) {
                "없는 카테고리입니다: ${row.category.trim()}"
            } else {
                invalidReason(row, terms) ?: terms.firstNotNullOfOrNull { (_, term) ->
                    val owner: Long? = owners[categoryId to term]
                    val earlier: Int? = seen[categoryId to term]
                    when {
                        owner != null && owner != target?.id -> "'$term' 은 키워드 '${keywordTerms[owner]}' 에 이미 있습니다"
                        earlier != null -> "'$term' 이 ${earlier}행과 겹칩니다"
                        else -> null
                    }
                }
            }
            if (error != null) {
                errors += DictionaryBulkReport.RowError(rowNo, error)
            } else {
                terms.forEach { seen[categoryId!! to it.second] = rowNo }
                plans += BulkPlan(categoryId!!, target, terms)
            }
        }
        if (errors.isNotEmpty()) return DictionaryBulkReport(0, 0, errors)

        val updates: List<BulkPlan> = plans.filter { it.target != null }
        modifiedConcurrently {
            conflictAs(ResultCode.CONFLICT_DICTIONARY_TERM) {
                updates.forEach { dictionaryRepository.deleteVariants(it.target!!.id!!) }
                // 글자는 같지만 수정 시각을 바꿔 버전 검사를 거친다
                updates.forEach { it.target!!.rename(it.terms.first().second) }
                dictionaryRepository.saveTerms(updates.map { it.target!! })
                val created: Iterator<DictionaryTerm> = dictionaryRepository.saveTerms(
                    plans.filter {
                        it.target == null
                    }.map { DictionaryTerm.keyword(it.categoryId, it.terms.first().second) },
                ).iterator()
                dictionaryRepository.saveTerms(
                    plans.flatMap { plan ->
                        val keyword: DictionaryTerm = plan.target ?: created.next()
                        plan.terms.drop(1).map { (type, term) -> DictionaryTerm.variant(keyword, type, term) }
                    },
                )
            }
        }
        return DictionaryBulkReport(plans.size - updates.size, updates.size, emptyList())
    }

    private class BulkPlan(
        val categoryId: Long,
        val target: DictionaryTerm?,
        val terms: List<Pair<DictionaryTermType, String>>,
    )

    /**
     * 발행 스냅샷용 사전 전체. 카테고리 id 오름차순, 키워드는 글자 오름차순(DB 정렬 규칙과 무관하게 같은 순서), 변형어는 등록순.
     * ponytail: 사전 전체를 메모리에 올린다. 용어가 수십만 건이 되면 카테고리 단위로 나눠 읽는다.
     */
    fun getSnapshot(): Map<DictionaryCategory, List<DictionaryKeyword>> {
        val termsByCategory: Map<Long, List<DictionaryTerm>> =
            dictionaryRepository.findAllTerms().groupBy { it.categoryId }
        return dictionaryRepository.findAllCategories().associateWith { category ->
            val terms: List<DictionaryTerm> = termsByCategory[category.id].orEmpty()
            val variants: Map<Long?, List<DictionaryTerm>> = terms.filter {
                it.keywordId != null
            }.groupBy { it.keywordId }
            terms.filter { it.termType == DictionaryTermType.KEYWORD }
                .sortedBy { it.term }
                .map { DictionaryKeyword.of(it, variants[it.id].orEmpty()) }
        }
    }

    private fun saveVariants(
        keyword: DictionaryTerm,
        terms: List<Pair<DictionaryTermType, String>>,
    ): List<DictionaryTerm> = dictionaryRepository.saveTerms(
        terms.drop(1).map { (type, term) ->
            DictionaryTerm.variant(keyword, type, term)
        },
    )

    /**
     * 키워드를 첫 원소로, 변형어를 동의어·오타·축약어 순으로 앞뒤 공백만 지워 돌려준다.
     * 빈 글자, 100자 초과, 목록당 50개 초과, 요청 안 같은 글자 중복은 400 이다.
     */
    private fun trimmedTerms(command: DictionaryCommand.KeywordTerms): List<Pair<DictionaryTermType, String>> {
        val terms: List<Pair<DictionaryTermType, String>> = trim(command)
        if (invalidReason(command, terms) != null) throw BusinessException(ResultCode.INVALID_PARAMETER)
        return terms
    }

    private fun trim(command: DictionaryCommand.KeywordTerms): List<Pair<DictionaryTermType, String>> =
        listOf(DictionaryTermType.KEYWORD to command.keyword.trim()) +
            listOf(
                DictionaryTermType.SYNONYM to command.synonyms,
                DictionaryTermType.TYPO to command.typos,
                DictionaryTermType.ABBREVIATION to command.abbreviations,
            ).flatMap { (type, list) -> list.map { type to it.trim() } }

    private fun invalidReason(
        command: DictionaryCommand.KeywordTerms,
        terms: List<Pair<DictionaryTermType, String>>,
    ): String? = when {
        listOf(command.synonyms, command.typos, command.abbreviations).any { it.size > MAX_VARIANTS } ->
            "동의어·오타·축약어는 각각 ${MAX_VARIANTS}개까지입니다"
        terms.any { it.second.isEmpty() } -> "빈 글자가 있습니다"
        terms.any { it.second.length > MAX_TERM_LENGTH } -> "${MAX_TERM_LENGTH}자를 넘는 글자가 있습니다"
        terms.distinctBy { it.second }.size != terms.size -> "같은 글자가 두 번 나옵니다"
        else -> null
    }

    private fun categoryName(name: String): String = name.trim().also {
        if (it.isEmpty() || it.length > MAX_CATEGORY_NAME_LENGTH) throw BusinessException(ResultCode.INVALID_PARAMETER)
    }

    private fun getCategory(id: Long): DictionaryCategory =
        dictionaryRepository.findCategory(id) ?: throw BusinessException(ResultCode.NOT_FOUND)

    private fun getKeyword(id: Long): DictionaryTerm =
        dictionaryRepository.findKeyword(id) ?: throw BusinessException(ResultCode.NOT_FOUND)

    private fun <T> conflictAs(code: ResultCode, block: () -> T): T = try {
        block()
    } catch (_: DataIntegrityViolationException) {
        throw BusinessException(code)
    }

    private fun <T> modifiedConcurrently(block: () -> T): T = try {
        block()
    } catch (_: OptimisticLockingFailureException) {
        throw BusinessException(ResultCode.CONFLICT_DICTIONARY_KEYWORD_MODIFIED)
    }

    companion object {
        private const val MAX_CATEGORY_NAME_LENGTH = 50
        private const val MAX_TERM_LENGTH = 100
        private const val MAX_VARIANTS = 50
        private const val MAX_BULK_ROWS = 1000
    }
}
