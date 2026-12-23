package com.neki.admin.dictionary.application

import com.neki.admin.dictionary.application.dto.AdminDictionaryResult
import com.neki.core.domain.vo.CountedPage
import com.neki.domain.dictionary.dto.DictionaryBulkResult
import com.neki.domain.dictionary.dto.DictionaryCommand
import com.neki.domain.dictionary.dto.DictionaryQuery
import com.neki.domain.dictionary.models.DictionaryCategory
import com.neki.domain.dictionary.models.DictionaryKeyword
import com.neki.domain.dictionary.service.DictionaryService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class AdminDictionaryFacade(private val dictionaryService: DictionaryService) {

    fun getCategories(): List<AdminDictionaryResult.CategoryInfo> {
        val counts: Map<Long, Long> = dictionaryService.countKeywordsByCategory()
        return dictionaryService.getCategories().map { categoryInfo(it, counts) }
    }

    @Transactional
    fun addCategory(command: DictionaryCommand.AddCategory): AdminDictionaryResult.CategoryInfo =
        categoryInfo(dictionaryService.addCategory(command), emptyMap())

    @Transactional
    fun renameCategory(command: DictionaryCommand.RenameCategory): AdminDictionaryResult.CategoryInfo =
        categoryInfo(dictionaryService.renameCategory(command), dictionaryService.countKeywordsByCategory())

    @Transactional
    fun deleteCategory(command: DictionaryCommand.DeleteCategory) {
        dictionaryService.deleteCategory(command)
    }

    fun getKeywords(query: DictionaryQuery.GetKeywords): AdminDictionaryResult.GetKeywords {
        val page: CountedPage<DictionaryKeyword> = dictionaryService.getKeywords(query)
        return AdminDictionaryResult.GetKeywords(page.totalCount, page.totalPages, page.items.map { keywordInfo(it) })
    }

    @Transactional
    fun addKeyword(command: DictionaryCommand.AddKeyword): AdminDictionaryResult.KeywordInfo =
        keywordInfo(dictionaryService.addKeyword(command))

    @Transactional
    fun updateKeyword(command: DictionaryCommand.UpdateKeyword): AdminDictionaryResult.KeywordInfo =
        keywordInfo(dictionaryService.updateKeyword(command))

    @Transactional
    fun deleteKeyword(command: DictionaryCommand.DeleteKeyword) {
        dictionaryService.deleteKeyword(command)
    }

    @Transactional
    fun bulkUpsertKeywords(command: DictionaryCommand.BulkUpsertKeywords): AdminDictionaryResult.BulkKeywords {
        val result: DictionaryBulkResult = dictionaryService.bulkUpsertKeywords(command)
        return AdminDictionaryResult.BulkKeywords(
            result.created,
            result.updated,
            result.errors.map { AdminDictionaryResult.RowError(it.row, it.message) },
        )
    }

    private fun categoryInfo(category: DictionaryCategory, counts: Map<Long, Long>) =
        AdminDictionaryResult.CategoryInfo(category.id!!, category.name, counts[category.id] ?: 0L)

    private fun keywordInfo(keyword: DictionaryKeyword) = AdminDictionaryResult.KeywordInfo(
        id = keyword.id,
        keyword = keyword.keyword,
        synonyms = keyword.synonyms,
        typos = keyword.typos,
        abbreviations = keyword.abbreviations,
        updatedAt = keyword.updatedAt,
    )
}
