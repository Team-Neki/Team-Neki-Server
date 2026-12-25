package com.neki.domain.dictionary.infra.persist.jpa

import com.neki.domain.dictionary.models.DictionaryTerm
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface JpaDictionaryTermRepository : JpaRepository<DictionaryTerm, Long> {
    fun existsByCategoryId(categoryId: Long): Boolean

    fun findAllByKeywordIdInOrderByIdAsc(keywordIds: Collection<Long>): List<DictionaryTerm>

    // 바로 실행되므로 같은 트랜잭션에서 이어 넣는 용어가 지운 용어와 UNIQUE 충돌하지 않는다
    @Modifying
    @Query("delete from DictionaryTerm t where t.keywordId = :keywordId")
    fun deleteVariants(@Param("keywordId") keywordId: Long): Int
}
