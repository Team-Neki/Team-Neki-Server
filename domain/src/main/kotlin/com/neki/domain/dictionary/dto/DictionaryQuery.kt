package com.neki.domain.dictionary.dto

import com.neki.core.domain.vo.Pagination

object DictionaryQuery {
    /**
     * query 가 있으면 키워드나 변형어 중 하나라도 대소문자 무시 부분일치하는 키워드만 남긴다. 키워드 글자 오름차순.
     */
    data class GetKeywords(val categoryId: Long, val query: String?, val pagination: Pagination) {
        // 앞뒤 공백을 지우고 비면 거르지 않는다
        val search: String?
            get() = query?.trim()?.ifEmpty { null }
    }
}
