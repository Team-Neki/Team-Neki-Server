package com.neki.admin.dictionary.api.dto

import com.neki.admin.dictionary.application.dto.AdminDictionaryResult
import com.neki.core.domain.vo.Pagination
import com.neki.domain.dictionary.dto.DictionaryCommand
import com.neki.domain.dictionary.dto.DictionaryQuery

object DictionaryAdminConverter {
    fun toAddCommand(request: DictionaryAdminDto.Request.SaveCategory): DictionaryCommand.AddCategory =
        DictionaryCommand.AddCategory(request.name)

    fun toRenameCommand(
        categoryId: Long,
        request: DictionaryAdminDto.Request.SaveCategory,
    ): DictionaryCommand.RenameCategory = DictionaryCommand.RenameCategory(categoryId, request.name)

    fun toQuery(categoryId: Long, request: DictionaryAdminDto.Request.GetKeywords): DictionaryQuery.GetKeywords =
        DictionaryQuery.GetKeywords(categoryId, request.query, Pagination(request.page, request.size))

    fun toAddCommand(categoryId: Long, request: DictionaryAdminDto.Request.SaveKeyword): DictionaryCommand.AddKeyword =
        DictionaryCommand.AddKeyword(
            categoryId,
            request.keyword,
            terms(request.synonyms),
            terms(request.typos),
            terms(request.abbreviations),
        )

    fun toUpdateCommand(
        keywordId: Long,
        request: DictionaryAdminDto.Request.SaveKeyword,
    ): DictionaryCommand.UpdateKeyword = DictionaryCommand.UpdateKeyword(
        keywordId,
        request.keyword,
        terms(request.synonyms),
        terms(request.typos),
        terms(request.abbreviations),
    )

    fun toBulkCommand(request: DictionaryAdminDto.Request.BulkKeywords): DictionaryCommand.BulkUpsertKeywords =
        DictionaryCommand.BulkUpsertKeywords(
            request.rows.map {
                DictionaryCommand.BulkKeyword(
                    it.category,
                    it.keyword,
                    terms(it.synonyms),
                    terms(it.typos),
                    terms(it.abbreviations),
                )
            },
        )

    fun toResponse(result: AdminDictionaryResult.BulkKeywords): DictionaryAdminDto.Response.BulkKeywords =
        DictionaryAdminDto.Response.BulkKeywords(
            result.created,
            result.updated,
            result.errors.map { DictionaryAdminDto.Response.RowError(it.row, it.message) },
        )

    fun toResponse(result: AdminDictionaryResult.CategoryInfo): DictionaryAdminDto.Response.CategoryInfo =
        DictionaryAdminDto.Response.CategoryInfo(result.id, result.name, result.keywordCount)

    fun toResponse(result: AdminDictionaryResult.GetKeywords): DictionaryAdminDto.Response.GetKeywords =
        DictionaryAdminDto.Response.GetKeywords(
            result.totalCount,
            result.totalPages,
            result.keywords.map {
                toResponse(it)
            },
        )

    fun toResponse(result: AdminDictionaryResult.KeywordInfo): DictionaryAdminDto.Response.KeywordInfo =
        DictionaryAdminDto.Response.KeywordInfo(
            id = result.id,
            keyword = result.keyword,
            synonyms = result.synonyms,
            typos = result.typos,
            abbreviations = result.abbreviations,
            updatedAt = result.updatedAt,
        )

    // null 원소는 빈 글자로 넘겨 도메인이 400 으로 거르게 한다
    private fun terms(values: List<String?>): List<String> = values.map { it ?: "" }
}
