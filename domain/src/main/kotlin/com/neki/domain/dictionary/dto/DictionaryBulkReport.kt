package com.neki.domain.dictionary.dto

/**
 * 일괄 등록 결과. errors 가 있으면 아무것도 저장하지 않았고 created·updated 는 0 이다. row 는 요청 rows 의 1부터 센 순번이다.
 */
data class DictionaryBulkReport(val created: Int, val updated: Int, val errors: List<RowError>) {
    data class RowError(val row: Int, val message: String)
}
