package com.neki.domain.dictionary.models

import java.time.LocalDateTime

/**
 * 키워드 하나와 그 변형어 목록. 변형어는 등록 순서(id 오름차순)다.
 */
data class DictionaryKeyword(
    val id: Long,
    val keyword: String,
    val synonyms: List<String>,
    val typos: List<String>,
    val abbreviations: List<String>,
    val updatedAt: LocalDateTime,
) {
    companion object {
        fun of(keyword: DictionaryTerm, variants: List<DictionaryTerm>): DictionaryKeyword {
            val sorted: List<DictionaryTerm> = variants.sortedBy { it.id }
            fun termsOf(type: DictionaryTermType): List<String> = sorted.filter { it.termType == type }.map { it.term }
            return DictionaryKeyword(
                id = keyword.id!!,
                keyword = keyword.term,
                synonyms = termsOf(DictionaryTermType.SYNONYM),
                typos = termsOf(DictionaryTermType.TYPO),
                abbreviations = termsOf(DictionaryTermType.ABBREVIATION),
                updatedAt = keyword.updatedAt!!,
            )
        }
    }
}
