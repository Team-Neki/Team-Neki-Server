package com.neki.domain.collaboration.infra.persist.jpa

import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.QCollaboration.collaboration
import com.querydsl.core.types.Predicate
import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository

/** 어드민 콜라보 목록 조회용 QueryDSL repository */
@Repository
class CollaborationQueryRepository(private val queryFactory: JPAQueryFactory) {

    /** 원문 게시일 최신순 고정. 게시일을 모르는 콜라보는 뒤에 둔다 */
    fun findAll(query: CollaborationQuery.GetAllCollaborations): List<Collaboration> = queryFactory
        .selectFrom(collaboration)
        .where(*conditions(query))
        .orderBy(collaboration.publishedOn.desc().nullsLast(), collaboration.id.desc())
        .offset(query.pagination.offset.toLong())
        .limit(query.pagination.size.toLong())
        .fetch()

    fun count(query: CollaborationQuery.GetAllCollaborations): Long = queryFactory
        .select(collaboration.count())
        .from(collaboration)
        .where(*conditions(query))
        .fetchOne() ?: 0L

    private fun conditions(query: CollaborationQuery.GetAllCollaborations): Array<Predicate?> = arrayOf(
        query.brandId?.let { collaboration.brandId.eq(it) },
        query.hidden?.let { collaboration.adminHidden.eq(it) },
        query.keyword?.let { matchesKeyword(it) },
    )

    // 앱에 보이는 값(관리자 값, 없으면 수집한 값)의 제목이나 본문에 있으면 검색된다
    private fun matchesKeyword(keyword: String): BooleanExpression =
        collaboration.adminTitle.coalesce(collaboration.title).containsIgnoreCase(keyword)
            .or(collaboration.adminExcerpt.coalesce(collaboration.excerpt).containsIgnoreCase(keyword))
}
