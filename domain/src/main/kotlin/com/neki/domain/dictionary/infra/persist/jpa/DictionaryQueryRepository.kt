package com.neki.domain.dictionary.infra.persist.jpa

import com.neki.domain.dictionary.dto.DictionaryQuery
import com.neki.domain.dictionary.models.DictionaryTerm
import com.neki.domain.dictionary.models.DictionaryTermType
import com.neki.domain.dictionary.models.QDictionaryTerm
import com.querydsl.core.types.Predicate
import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.core.types.dsl.NumberExpression
import com.querydsl.jpa.JPAExpressions
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository

@Repository
class DictionaryQueryRepository(private val queryFactory: JPAQueryFactory) {

    // 전체 건수를 따로 세므로 hasNext 판단용 초과 조회가 필요 없다
    fun findKeywords(query: DictionaryQuery.GetKeywords): List<DictionaryTerm> = queryFactory
        .selectFrom(keyword)
        .where(*conditions(query))
        .orderBy(keyword.term.asc())
        .offset(query.pagination.offset.toLong())
        .limit(query.pagination.size.toLong())
        .fetch()

    fun countKeywords(query: DictionaryQuery.GetKeywords): Long = queryFactory
        .select(keyword.count())
        .from(keyword)
        .where(*conditions(query))
        .fetchOne() ?: 0L

    fun countKeywordsByCategory(): Map<Long, Long> {
        val count: NumberExpression<Long> = keyword.count()
        return queryFactory
            .select(keyword.categoryId, count)
            .from(keyword)
            .where(keyword.termType.eq(DictionaryTermType.KEYWORD))
            .groupBy(keyword.categoryId)
            .fetch()
            .associate { it.get(keyword.categoryId)!! to it.get(count)!! }
    }

    private fun conditions(query: DictionaryQuery.GetKeywords): Array<Predicate?> = arrayOf(
        keyword.categoryId.eq(query.categoryId),
        keyword.termType.eq(DictionaryTermType.KEYWORD),
        query.search?.let { matches(it) },
    )

    // 키워드 글자나 변형어 중 하나라도 부분일치하면 검색된다
    private fun matches(search: String): BooleanExpression = keyword.term.containsIgnoreCase(search).or(
        JPAExpressions.selectOne()
            .from(variant)
            .where(variant.keywordId.eq(keyword.id), variant.term.containsIgnoreCase(search))
            .exists(),
    )

    companion object {
        private val keyword = QDictionaryTerm("keyword")
        private val variant = QDictionaryTerm("variant")
    }
}
