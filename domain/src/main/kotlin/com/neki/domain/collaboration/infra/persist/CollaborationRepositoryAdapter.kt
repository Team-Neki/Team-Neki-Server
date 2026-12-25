package com.neki.domain.collaboration.infra.persist

import com.neki.core.domain.vo.Pagination
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationCondition
import com.neki.domain.collaboration.models.CollaborationCount
import com.neki.domain.collaboration.models.CollaborationSourceType
import com.neki.domain.collaboration.models.CollaborationStatus
import com.neki.domain.collaboration.repository.CollaborationRepository
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.LocalDate

/**
 * fileName       : CollaborationRepositoryAdapter
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : Workflow 가 쓰는 TB_COLLABORATION, TB_COLLABORATION_IMAGE 를 SQL 로 읽는다.
 *   상태는 저장하지 않는 값인데 상태 필터·정렬·칩 집계를 DB 에서 해야 페이징이 맞아서,
 *   관리자 값을 반영한 기간과 오늘(:today)로 상태를 계산하는 CTE 를 모든 조회가 같이 쓴다.
 *
 *   - 기간: admin_period_override 면 admin_start_on, admin_end_on 을 NULL 까지 그대로, 아니면 start_on, end_on
 *   - 기준 시작일(reference_on): 시작일이 없으면 게시일, 그것도 없으면 처음 수집한 날. 상태·신규·정렬에만 쓰고 응답하지 않는다
 *   - 상태: 오늘 < 기준 시작일이면 UPCOMING, 종료일이 있고 오늘 > 종료일이면 END, 그 밖은 ONGOING
 *   - 신규: 기준 시작일부터 7일 동안(0 <= 오늘 - 기준 시작일 < 7)
 */
@Repository
class CollaborationRepositoryAdapter(private val jdbc: NamedParameterJdbcTemplate) : CollaborationRepository {

    override fun findAll(condition: CollaborationCondition, pagination: Pagination): List<Collaboration> {
        val params: MapSqlParameterSource = params(condition)
            .addValue("limit", pagination.limit)
            .addValue("offset", pagination.offset)

        return jdbc.query(
            """
            ${withCollaboration(condition)}
            SELECT $COLUMNS
            FROM collaboration v
            ${statusClause(condition)}
            ORDER BY CASE v.status WHEN 'ONGOING' THEN 0 WHEN 'UPCOMING' THEN 1 ELSE 2 END,
                     v.reference_on DESC,
                     v.id DESC
            LIMIT :limit OFFSET :offset
            """.trimIndent(),
            params,
            COLLABORATION_MAPPER,
        )
    }

    override fun countByBrandAndStatus(condition: CollaborationCondition): List<CollaborationCount> = jdbc.query(
        """
        ${withCollaboration(condition)}
        SELECT v.brand_id, v.status, COUNT(*) AS collaboration_count
        FROM collaboration v
        ${statusClause(condition)}
        GROUP BY v.brand_id, v.status
        """.trimIndent(),
        params(condition),
    ) { rs: ResultSet, _: Int ->
        CollaborationCount(
            brandId = rs.getLong("brand_id"),
            status = CollaborationStatus.valueOf(rs.getString("status")),
            count = rs.getInt("collaboration_count"),
        )
    }

    override fun findById(id: Long, condition: CollaborationCondition): Collaboration? = jdbc.query(
        """
        ${withCollaboration(condition, "AND c.id = :id")}
        SELECT $COLUMNS
        FROM collaboration v
        """.trimIndent(),
        params(condition).addValue("id", id),
        COLLABORATION_MAPPER,
    ).firstOrNull()

    /**
     * 숨김과 이미지 없는 콜라보를 빼고, 관리자 값을 반영한 이름·본문·기간과 상태·신규 여부를 계산한다
     */
    private fun withCollaboration(condition: CollaborationCondition, extraClause: String = ""): String = """
        WITH effective AS (
            SELECT c.id,
                   c.brand_id,
                   c.source_type,
                   c.source_url,
                   COALESCE(c.admin_title, c.title) AS name,
                   COALESCE(c.admin_excerpt, c.excerpt) AS description,
                   CASE WHEN c.admin_period_override THEN c.admin_start_on ELSE c.start_on END AS start_on,
                   CASE WHEN c.admin_period_override THEN c.admin_end_on ELSE c.end_on END AS end_on,
                   COALESCE(
                       CASE WHEN c.admin_period_override THEN c.admin_start_on ELSE c.start_on END,
                       c.published_on,
                       CAST(c.first_observed_at AS DATE)
                   ) AS reference_on
            FROM TB_COLLABORATION c
            WHERE c.admin_hidden = FALSE
              AND c.brand_id IN (:brandIds)
              AND EXISTS (SELECT 1 FROM TB_COLLABORATION_IMAGE i WHERE i.collaboration_id = c.id)
              ${if (condition.excludeIds.isNotEmpty()) "AND c.id NOT IN (:excludeIds)" else ""}
              $extraClause
        ),
        collaboration AS (
            SELECT e.*,
                   CASE
                       WHEN CAST(:today AS DATE) < e.reference_on THEN 'UPCOMING'
                       WHEN e.end_on IS NOT NULL AND CAST(:today AS DATE) > e.end_on THEN 'END'
                       ELSE 'ONGOING'
                   END AS status,
                   (CAST(:today AS DATE) - e.reference_on) BETWEEN 0 AND 6 AS is_new
            FROM effective e
        )
    """.trimIndent()

    private fun statusClause(condition: CollaborationCondition): String =
        if (condition.statuses.isNotEmpty()) "WHERE v.status IN (:statuses)" else ""

    private fun params(condition: CollaborationCondition): MapSqlParameterSource = MapSqlParameterSource()
        .addValue("brandIds", condition.brandIds)
        .addValue("excludeIds", condition.excludeIds)
        .addValue("statuses", condition.statuses.map { it.name })
        .addValue("today", condition.today)

    companion object {
        private val COLUMNS: String = """
            v.id, v.brand_id, v.name, v.description, v.start_on, v.end_on, v.status, v.is_new, v.source_url, v.source_type,
            ARRAY(
                SELECT i.storage_key FROM TB_COLLABORATION_IMAGE i WHERE i.collaboration_id = v.id ORDER BY i.image_order
            ) AS image_keys
        """.trimIndent()

        private val COLLABORATION_MAPPER: RowMapper<Collaboration> = RowMapper { rs: ResultSet, _: Int ->
            @Suppress("UNCHECKED_CAST")
            val imageKeys: Array<String> = rs.getArray("image_keys").array as Array<String>

            Collaboration(
                id = rs.getLong("id"),
                brandId = rs.getLong("brand_id"),
                name = rs.getString("name"),
                description = rs.getString("description"),
                startOn = rs.getObject("start_on", LocalDate::class.java),
                endOn = rs.getObject("end_on", LocalDate::class.java),
                status = CollaborationStatus.valueOf(rs.getString("status")),
                isNew = rs.getBoolean("is_new"),
                sourceUrl = rs.getString("source_url"),
                sourceType = CollaborationSourceType.valueOf(rs.getString("source_type")),
                imageKeys = imageKeys.toList(),
            )
        }
    }
}
