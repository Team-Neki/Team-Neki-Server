package com.neki.api.e2e.collaboration

import com.neki.api.e2e.map.MapE2ETestBase
import com.neki.core.code.ResultCode
import com.neki.domain.brand.models.Brand
import com.neki.domain.collaboration.models.Collaboration
import io.restassured.RestAssured
import io.restassured.http.ContentType
import io.restassured.response.ValidatableResponse
import org.hamcrest.Matchers.endsWith
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.ActiveProfiles
import java.time.LocalDate

/**
 * fileName       : CollaborationE2ETest
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 배너·목록·필터·상세 E2E 테스트. 정렬·상태 경계는 CollaborationFeedTest 가 맡는다
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CollaborationE2ETest : MapE2ETestBase() {

    @LocalServerPort
    private var port: Int = 0

    private lateinit var accessToken: String
    private lateinit var photoism: Brand
    private lateinit var lifeFourCuts: Brand

    private val today: LocalDate = Collaboration.today()

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"
        accessToken = createTestUserAndToken().second
        photoism = createBrand("포토이즘", "PHOTOISM")
        lifeFourCuts = createBrand("인생네컷", "LIFEFOURCUTS")
    }

    /** Workflow enrich 처럼 게시물과 이미지 2장을 넣는다 */
    private fun insertCollaboration(
        brand: Brand,
        title: String?,
        start: LocalDate? = null,
        end: LocalDate? = null,
        firstObserved: LocalDate = today,
    ): Long {
        val id: Long = jdbcTemplate.queryForObject(
            """
            INSERT INTO tb_collaboration (brand_id, source_type, external_id, source_url, title, excerpt, start_on,
                end_on, first_observed_at, source_observed_at, created_at, updated_at)
            VALUES (?, 'INSTAGRAM', md5(random()::text), 'https://www.instagram.com/p/test/', ?, '본문', ?, ?, ?, ?, ?, ?)
            RETURNING id
            """.trimIndent(),
            Long::class.java,
            brand.id,
            title,
            start,
            end,
            firstObserved.atStartOfDay(),
            firstObserved.atStartOfDay(),
            firstObserved.atStartOfDay(),
            firstObserved.atStartOfDay(),
        )!!
        listOf(1, 0).forEach { order ->
            jdbcTemplate.update(
                "INSERT INTO tb_collaboration_image (collaboration_id, image_order, storage_key) VALUES (?, ?, ?)",
                id,
                order,
                "collaboration/$id-$order.webp",
            )
        }
        return id
    }

    private fun post(path: String, body: String): ValidatableResponse = RestAssured.given()
        .header("Authorization", "Bearer $accessToken")
        .contentType(ContentType.JSON)
        .body(body)
        .`when`()
        .post(path)
        .then()

    private fun get(path: String): ValidatableResponse = RestAssured.given()
        .header("Authorization", "Bearer $accessToken")
        .`when`()
        .get(path)
        .then()

    @Test
    @DisplayName("목록 - 수집일 최신순으로 나누어 내려주고 숨긴 콜라보는 뺀다")
    fun list() {
        val old: Long = insertCollaboration(photoism, "오래된 콜라보", firstObserved = today.minusDays(5))
        val opened: Long = insertCollaboration(photoism, "진행 중", start = today, end = today.plusDays(3))
        val ended: Long = insertCollaboration(lifeFourCuts, "종료", start = today.minusDays(9), end = today.minusDays(1))
        val hidden: Long = insertCollaboration(photoism, "숨김")
        jdbcTemplate.update("UPDATE tb_collaboration SET admin_hidden = TRUE WHERE id = ?", hidden)

        post("/api/v1/collaborations", """{"filterGroup": {}, "page": 0, "size": 2}""")
            .statusCode(200)
            .body("resultCode", equalTo(ResultCode.SUCCESS.code))
            .body("data.collaborations.collaborationId", equalTo(listOf(ended.toInt(), opened.toInt())))
            .body("data.collaborations.status", equalTo(listOf("END", "ONGOING")))
            .body("data.collaborations[1].collaborationName", equalTo("진행 중"))
            .body("data.collaborations[1].brandName", equalTo("포토이즘"))
            .body("data.collaborations[1].isNew", equalTo(true))
            .body(
                "data.collaborations[1].collaborationImageUrl",
                endsWith("/file/image/collaboration/$opened-0.webp"),
            )
            .body("data.hasNext", equalTo(true))

        post("/api/v1/collaborations", """{"filterGroup": {}, "page": 1, "size": 2}""")
            .body("data.collaborations.collaborationId", equalTo(listOf(old.toInt())))
            .body("data.collaborations[0].endDate", nullValue())
            .body("data.collaborations[0].isNew", equalTo(false))
            .body("data.hasNext", equalTo(false))
    }

    @Test
    @DisplayName("목록 - 브랜드·상태·제외 필터를 함께 건다")
    fun filters() {
        val expected: Long = insertCollaboration(photoism, "진행 중")
        val excluded: Long = insertCollaboration(photoism, "지금 보는 콜라보")
        insertCollaboration(photoism, "종료", end = today.minusDays(1))
        insertCollaboration(lifeFourCuts, "다른 브랜드")

        post(
            "/api/v1/collaborations",
            """
            {"filterGroup": {
                "brandFilter": {"brands": [{"brandId": ${photoism.id}}]},
                "statusFilter": {"statuses": [{"type": "ONGOING"}, {"type": "UPCOMING"}]},
                "excludeCollaborationFilter": {"collaborations": [{"collaborationId": $excluded}]}
            }}
            """,
        )
            .body("data.collaborations.collaborationId", equalTo(listOf(expected.toInt())))
    }

    @Test
    @DisplayName("목록 - size 가 범위를 벗어나면 D-01")
    fun invalidSize() {
        post("/api/v1/collaborations", """{"filterGroup": {}, "size": 101}""")
            .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
    }

    @Test
    @DisplayName("필터 - 콜라보가 있는 브랜드만 내려주고 고르지 않은 브랜드도 0건으로 남긴다")
    fun filterChips() {
        createBrand("포토그레이", "PHOTOGRAY")
        insertCollaboration(photoism, "진행 중")
        insertCollaboration(lifeFourCuts, "예정", start = today.plusDays(1))

        post(
            "/api/v1/collaborations/filter",
            """{"filterGroup": {"brandFilter": {"brands": [{"brandId": ${photoism.id}}]}}}""",
        )
            .statusCode(200)
            .body("data.brandFilter.name", equalTo(listOf("포토이즘", "인생네컷")))
            .body("data.brandFilter.count", equalTo(listOf(1, 0)))
            .body("data.statusFilter.type", equalTo(listOf("ONGOING", "UPCOMING", "END")))
            .body("data.statusFilter.count", equalTo(listOf(1, 0, 0)))
    }

    @Test
    @DisplayName("필터 - 브랜드 칩은 사용자가 지도에서 정한 브랜드 순서를 따른다")
    fun filterChipsInUserOrder() {
        insertCollaboration(photoism, "포토이즘 콜라보")
        insertCollaboration(lifeFourCuts, "인생네컷 콜라보")
        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .contentType(ContentType.JSON)
            .body("""{"brandIds": [${lifeFourCuts.id}, ${photoism.id}]}""")
            .`when`()
            .put("/api/photo-booths/brand/order")
            .then()
            .statusCode(200)

        post("/api/v1/collaborations/filter", """{"filterGroup": {}}""")
            .statusCode(200)
            .body("data.brandFilter.name", equalTo(listOf("인생네컷", "포토이즘")))
    }

    @Test
    @DisplayName("배너 - 진행 중 콜라보만 시작일 최신순으로 내려준다")
    fun banners() {
        val first: Long = insertCollaboration(photoism, "오늘 시작", start = today)
        val second: Long = insertCollaboration(lifeFourCuts, "지난달 시작", start = today.minusDays(20))
        insertCollaboration(photoism, "예정", start = today.plusDays(1))

        get("/api/v1/collaborations/banners")
            .statusCode(200)
            .body("data.collaborations.collaborationId", equalTo(listOf(first.toInt(), second.toInt())))
    }

    @Test
    @DisplayName("상세 - 이미지를 원문 순서로, 관리자가 고친 값을 우선해 내려준다")
    fun detail() {
        val id: Long = insertCollaboration(photoism, "원래 제목", start = today.minusDays(3), end = today.minusDays(1))
        jdbcTemplate.update(
            """
            UPDATE tb_collaboration
            SET admin_title = '고친 제목', admin_excerpt = '고친 본문', admin_period_override = TRUE, admin_start_on = ?
            WHERE id = ?
            """.trimIndent(),
            today.minusDays(2),
            id,
        )

        get("/api/v1/collaborations/$id")
            .statusCode(200)
            .body("data.collaborationId", equalTo(id.toInt()))
            .body("data.collaborationName", equalTo("고친 제목"))
            .body("data.description", equalTo("고친 본문"))
            .body("data.status", equalTo("ONGOING"))
            .body("data.endDate", nullValue())
            .body("data.collaborationImages[0].imageUrl", endsWith("/file/image/collaboration/$id-0.webp"))
            .body("data.collaborationImages[1].imageUrl", endsWith("/file/image/collaboration/$id-1.webp"))
            .body("data.sourceType", equalTo("INSTAGRAM"))
    }

    @Test
    @DisplayName("상세 - 없거나 숨긴 콜라보는 D-04")
    fun detailNotFound() {
        val hidden: Long = insertCollaboration(photoism, "숨김")
        jdbcTemplate.update("UPDATE tb_collaboration SET admin_hidden = TRUE WHERE id = ?", hidden)

        listOf(hidden, 999_999L).forEach { id ->
            get("/api/v1/collaborations/$id").body("resultCode", equalTo(ResultCode.NOT_FOUND.code))
        }
    }
}
