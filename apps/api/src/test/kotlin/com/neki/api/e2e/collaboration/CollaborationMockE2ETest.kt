package com.neki.api.e2e.collaboration

import com.neki.api.e2e.E2ETestBase
import com.neki.core.code.ResultCode
import io.restassured.RestAssured
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.everyItem
import org.hamcrest.Matchers.hasItem
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.ActiveProfiles

/**
 * fileName       : CollaborationMockE2ETest
 * author         : claude
 * date           : 2026. 12. 13.
 * description    : 콜라보 mock API(목록·필터·상세) E2E 테스트. mock 데이터 25건 기준
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CollaborationMockE2ETest : E2ETestBase() {

    @LocalServerPort
    private var port: Int = 0

    private lateinit var accessToken: String

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"
        accessToken = createTestUserAndToken().second
    }

    private fun post(path: String, body: String) = RestAssured.given()
        .header("Authorization", "Bearer $accessToken")
        .contentType(ContentType.JSON)
        .body(body)
        .`when`()
        .post(path)
        .then()
        .statusCode(200)
        .body("resultCode", equalTo(ResultCode.SUCCESS.code))

    @Test
    @DisplayName("목록 - 페이지를 나눠 주고 마지막 페이지면 hasNext 가 false")
    fun pagination() {
        post("/api/v1/collaborations?page=0&size=10", """{"filterGroup": {}}""")
            .body("data.collaborations", hasSize<Any>(10))
            .body("data.hasNext", equalTo(true))

        post("/api/v1/collaborations?page=2&size=10", """{"filterGroup": {}}""")
            .body("data.collaborations", hasSize<Any>(5))
            .body("data.hasNext", equalTo(false))

        post("/api/v1/collaborations?page=3&size=10", """{"filterGroup": {}}""")
            .body("data.collaborations", hasSize<Any>(0))
            .body("data.hasNext", equalTo(false))
    }

    @Test
    @DisplayName("목록 - 브랜드·상태·제외 필터를 함께 적용한다")
    fun filters() {
        post(
            "/api/v1/collaborations?size=100",
            """
            {"filterGroup": {
                "brandFilter": {"brands": [{"brandId": 1}]},
                "statusFilter": {"type": "ONGOING"},
                "exceptCollaborationFilter": {"collaborations": [{"collaborationId": 1}]}
            }}
            """,
        )
            .body("data.collaborations.brandId", everyItem(equalTo(1)))
            .body("data.collaborations.status", everyItem(equalTo("ONGOING")))
            .body("data.collaborations.collaborationId", not(hasItem(1)))
    }

    @Test
    @DisplayName("필터 - 칩마다 자기 필터만 빼고 센다")
    fun filterCounts() {
        // 포토이즘(1) + 종료: 브랜드 칩은 브랜드 필터를 무시하고 종료만, 상태 칩은 상태 필터를 무시하고 포토이즘만 센다
        post(
            "/api/v1/collaborations/filter",
            """{"filterGroup": {"brandFilter": {"brands": [{"brandId": 1}]}, "statusFilter": {"type": "END"}}}""",
        )
            .body("data.brandFilter.id", equalTo(listOf(3, 4, 5)))
            .body("data.brandFilter.count.sum()", equalTo(7))
            .body("data.statusFilter.type", equalTo(listOf("ONGOING", "UPCOMING", "END")))
            .body("data.statusFilter.count", equalTo(listOf(4, 1, 0)))

        // 브랜드 칩 count 합 = 브랜드 필터 없이 같은 상태로 조회한 목록 건수
        post("/api/v1/collaborations?size=100", """{"filterGroup": {"statusFilter": {"type": "END"}}}""")
            .body("data.collaborations", hasSize<Any>(7))
    }

    @Test
    @DisplayName("상세 - 있으면 상세를, 없으면 D-04")
    fun detail() {
        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .`when`()
            .get("/api/v1/collaborations/1")
            .then()
            .statusCode(200)
            .body("data.collaborationId", equalTo(1))
            .body("data.brandName", equalTo("포토이즘"))
            .body("data.sourceType", equalTo("INSTAGRAM"))

        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .`when`()
            .get("/api/v1/collaborations/999")
            .then()
            .body("resultCode", equalTo(ResultCode.NOT_FOUND.code))
    }
}
