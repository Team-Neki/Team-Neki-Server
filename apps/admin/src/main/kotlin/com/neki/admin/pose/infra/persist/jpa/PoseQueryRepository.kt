package com.neki.admin.pose.infra.persist.jpa

import com.neki.domain.pose.dto.PoseQuery
import com.neki.domain.pose.models.Pose
import com.neki.domain.pose.models.QPose.pose
import com.querydsl.core.types.Predicate
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository

/**
 * fileName       : PoseQueryRepository
 * author         : koo
 * date           : 2026. 8. 10.
 * description    : 어드민 포즈 목록 조회용 QueryDSL repository
 */
@Repository
class PoseQueryRepository(private val queryFactory: JPAQueryFactory) {

    fun findAll(query: PoseQuery.GetAllPoses): List<Pose> = queryFactory
        .selectFrom(pose)
        .where(*conditions(query))
        // 어드민 목록은 최신순 고정이라 Pagination.sortOrder 는 쓰지 않는다
        // 일괄 등록으로 createdAt 이 같은 행이 페이지 사이에서 중복·누락되지 않도록 id 로 한 번 더 정렬한다
        .orderBy(pose.createdAt.desc(), pose.id.desc())
        .offset(query.pagination.offset.toLong())
        // 전체 건수를 따로 세므로 hasNext 판단용 초과 조회(Pagination.limit)가 필요 없다
        .limit(query.pagination.size.toLong())
        .fetch()

    fun count(query: PoseQuery.GetAllPoses): Long = queryFactory
        .select(pose.count())
        .from(pose)
        .where(*conditions(query))
        .fetchOne() ?: 0L

    fun findExistingSourceKeys(sourceKeys: Collection<String>): Set<String> {
        if (sourceKeys.isEmpty()) return emptySet()

        return queryFactory
            .select(pose.sourceKey)
            .from(pose)
            .where(pose.sourceKey.`in`(sourceKeys))
            .fetch()
            .filterNotNull()
            .toSet()
    }

    private fun conditions(query: PoseQuery.GetAllPoses): Array<Predicate?> = arrayOf(
        query.headCount?.let { pose.headCount.eq(it) },
        query.relation?.let { pose.relation.eq(it) },
    )
}
