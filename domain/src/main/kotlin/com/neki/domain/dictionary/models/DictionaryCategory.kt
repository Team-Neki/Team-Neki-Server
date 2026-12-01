package com.neki.domain.dictionary.models

import com.neki.core.domain.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

/**
 * 검색 사전 카테고리 (V54). 브랜드·지점명·지하철로 시작하고 관리자가 추가·이름 변경·삭제한다.
 * 이름은 UNIQUE 다. unique = true 는 H2 테스트 스키마에도 같은 제약을 만들려고 적는다.
 */
@Entity
@Table(name = "TB_DICTIONARY_CATEGORY")
class DictionaryCategory(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "name", nullable = false, length = 50, unique = true)
    var name: String,
) : BaseTimeEntity() {
    fun rename(name: String) {
        this.name = name
    }
}
