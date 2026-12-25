package com.neki.domain.dictionary.dto

/**
 * 검색 사전 명령. 모든 글자는 앞뒤 공백만 지우고 대소문자·안쪽 공백은 입력 그대로 저장한다.
 */
object DictionaryCommand {
    data class AddCategory(val name: String)

    data class RenameCategory(val categoryId: Long, val name: String)

    data class DeleteCategory(val categoryId: Long)

    /**
     * 키워드와 세 변형어 목록. 등록과 수정이 같은 규칙으로 검증한다.
     */
    interface KeywordTerms {
        val keyword: String
        val synonyms: List<String>
        val typos: List<String>
        val abbreviations: List<String>
    }

    data class AddKeyword(
        val categoryId: Long,
        override val keyword: String,
        override val synonyms: List<String>,
        override val typos: List<String>,
        override val abbreviations: List<String>,
    ) : KeywordTerms

    /**
     * 키워드 글자와 세 목록을 통째로 바꾼다.
     */
    data class UpdateKeyword(
        val keywordId: Long,
        override val keyword: String,
        override val synonyms: List<String>,
        override val typos: List<String>,
        override val abbreviations: List<String>,
    ) : KeywordTerms

    data class DeleteKeyword(val keywordId: Long)

    /**
     * 일괄 등록 한 행. 카테고리는 이름으로 찾는다.
     */
    data class BulkKeyword(
        val category: String,
        override val keyword: String,
        override val synonyms: List<String>,
        override val typos: List<String>,
        override val abbreviations: List<String>,
    ) : KeywordTerms

    data class BulkUpsertKeywords(val rows: List<BulkKeyword>)
}
