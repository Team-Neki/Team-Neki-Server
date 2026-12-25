package com.neki.admin.dictionary.application.dto

import java.time.LocalDateTime

object AdminDictionaryResult {
    data class CategoryInfo(val id: Long, val name: String, val keywordCount: Long)

    data class GetKeywords(val totalCount: Long, val totalPages: Int, val keywords: List<KeywordInfo>)

    data class KeywordInfo(
        val id: Long,
        val keyword: String,
        val synonyms: List<String>,
        val typos: List<String>,
        val abbreviations: List<String>,
        val updatedAt: LocalDateTime,
    )

    data class BulkKeywords(val created: Int, val updated: Int, val errors: List<RowError>)

    data class RowError(val row: Int, val message: String)
}
