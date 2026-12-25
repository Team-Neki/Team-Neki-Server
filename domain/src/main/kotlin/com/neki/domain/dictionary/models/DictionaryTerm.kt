package com.neki.domain.dictionary.models

import com.neki.core.domain.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import jakarta.persistence.Version
import java.time.LocalDateTime

/**
 * 사전 용어 (V55). 키워드와 그 변형어(동의어·오타·축약어)를 한 테이블에 둔다. 변형어는 keywordId 로 키워드 행을 가리킨다.
 * 카테고리 안에서 모든 용어는 글자 그대로 UNIQUE 다. 엔티티에도 적어 H2 테스트 스키마에 같은 제약을 만든다.
 */
@Entity
@Table(
    name = "TB_DICTIONARY_TERM",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_dictionary_term_category_term", columnNames = ["category_id", "term"]),
    ],
)
class DictionaryTerm(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "category_id", nullable = false)
    val categoryId: Long,

    // 키워드면 null, 변형어면 키워드 행 id
    @Column(name = "keyword_id", nullable = true)
    val keywordId: Long? = null,

    @Column(name = "term", nullable = false, length = 100)
    var term: String,

    @Column(name = "term_type", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    val termType: DictionaryTermType,
) : BaseTimeEntity() {

    // 키워드 수정·삭제가 동시에 일어나면 나중 요청의 UPDATE·DELETE 가 0 행이 되어 실패한다 (변형어가 섞여 저장되는 것을 막음)
    @Version
    @Column(name = "version", nullable = false)
    var version: Long = 0

    // 변형어만 바뀐 수정도 키워드의 수정 시각을 갱신한다
    fun rename(term: String) {
        this.term = term
        updatedAt = LocalDateTime.now()
    }

    companion object {
        fun keyword(categoryId: Long, term: String): DictionaryTerm =
            DictionaryTerm(categoryId = categoryId, term = term, termType = DictionaryTermType.KEYWORD)

        fun variant(keyword: DictionaryTerm, type: DictionaryTermType, term: String): DictionaryTerm =
            DictionaryTerm(categoryId = keyword.categoryId, keywordId = keyword.id!!, term = term, termType = type)
    }
}

enum class DictionaryTermType {
    KEYWORD,
    SYNONYM,
    TYPO,
    ABBREVIATION,
}
