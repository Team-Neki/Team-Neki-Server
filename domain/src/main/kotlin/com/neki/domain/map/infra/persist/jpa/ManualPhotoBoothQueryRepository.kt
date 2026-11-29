package com.neki.domain.map.infra.persist.jpa

import com.neki.domain.map.dto.ManualPhotoBoothQuery
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.map.models.QManualPhotoBooth.manualPhotoBooth
import com.querydsl.core.types.Predicate
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.stereotype.Repository

@Repository
class ManualPhotoBoothQueryRepository(private val queryFactory: JPAQueryFactory) {

    // 최근 등록순 고정. 전체 건수를 따로 세므로 hasNext 판단용 초과 조회가 필요 없다
    fun findAll(query: ManualPhotoBoothQuery.GetManualPhotoBooths): List<ManualPhotoBooth> = queryFactory
        .selectFrom(manualPhotoBooth)
        .where(*conditions(query))
        .orderBy(manualPhotoBooth.id.desc())
        .offset(query.pagination.offset.toLong())
        .limit(query.pagination.size.toLong())
        .fetch()

    fun count(query: ManualPhotoBoothQuery.GetManualPhotoBooths): Long = queryFactory
        .select(manualPhotoBooth.count())
        .from(manualPhotoBooth)
        .where(*conditions(query))
        .fetchOne() ?: 0L

    private fun conditions(query: ManualPhotoBoothQuery.GetManualPhotoBooths): Array<Predicate?> = arrayOf(
        manualPhotoBooth.deletedAt.isNull,
        query.brandId?.let { manualPhotoBooth.brandId.eq(it) },
    )
}
