package com.neki.admin.dictionary.api.dto

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.time.LocalDateTime

/**
 * 글자 입력은 앞뒤 공백만 지우고 그대로 저장한다. 빈 글자·길이·개수·요청 안 중복은 도메인이 400 D-01 로 거른다.
 */
object DictionaryAdminDto {
    class Request {
        // 앞뒤 공백을 지운 뒤 1~50자
        data class SaveCategory(val name: String)

        data class GetKeywords(
            // 앞뒤 공백을 지우고 비면 거르지 않는다
            val query: String? = null,
            @field:Min(value = 0, message = "page는 0 이상이어야 합니다.")
            val page: Int = DEFAULT_PAGE,
            @field:Min(value = 1, message = "size는 1 이상이어야 합니다.")
            @field:Max(value = MAX_SIZE, message = "size는 {value} 이하여야 합니다.")
            val size: Int = DEFAULT_SIZE,
        )

        /**
         * 각 글자는 앞뒤 공백을 지운 뒤 1~100자, 목록마다 50개 이하. 키워드와 세 목록을 통틀어 같은 글자가 두 번 나오면 400 이다.
         * null 원소는 빈 글자로 보아 400 이다.
         */
        data class SaveKeyword(
            val keyword: String,
            val synonyms: List<String?> = emptyList(),
            val typos: List<String?> = emptyList(),
            val abbreviations: List<String?> = emptyList(),
        )

        /**
         * 일괄 등록. 행마다 SaveKeyword 와 같은 규칙이고 category 는 카테고리 이름이다. 1~1000행.
         */
        data class BulkKeywords(val rows: List<BulkKeyword>)

        data class BulkKeyword(
            val category: String,
            val keyword: String,
            val synonyms: List<String?> = emptyList(),
            val typos: List<String?> = emptyList(),
            val abbreviations: List<String?> = emptyList(),
        )

        companion object {
            const val DEFAULT_PAGE = 0
            const val DEFAULT_SIZE = 20
            const val MAX_SIZE = 100L
        }
    }

    class Response {
        data class CategoryInfo(val id: Long, val name: String, val keywordCount: Long)

        // totalCount 는 현재 페이지가 아니라 조건에 맞는 전체 키워드 수다
        data class GetKeywords(val totalCount: Long, val totalPages: Int, val keywords: List<KeywordInfo>)

        // 변형어 목록은 등록순
        data class KeywordInfo(
            val id: Long,
            val keyword: String,
            val synonyms: List<String>,
            val typos: List<String>,
            val abbreviations: List<String>,
            val updatedAt: LocalDateTime,
        )

        // errors 가 비어 있으면 모두 저장했고, 있으면 아무것도 저장하지 않았다. row 는 요청 rows 의 1부터 센 순번
        data class BulkKeywords(val created: Int, val updated: Int, val errors: List<RowError>)

        data class RowError(val row: Int, val message: String)
    }
}
