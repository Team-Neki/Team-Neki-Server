package com.neki.api.e2e.collaboration

import com.neki.api.e2e.E2ETestBase
import com.neki.core.code.ResultCode
import io.restassured.RestAssured
import io.restassured.http.ContentType
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.endsWith
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.everyItem
import org.hamcrest.Matchers.hasItem
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.isOneOf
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
    @DisplayName("목록 - body 의 page, size 로 페이지를 나누고 마지막 페이지면 hasNext 가 false")
    fun pagination() {
        post("/api/v1/collaborations", """{"filterGroup": {}, "page": 0, "size": 10}""")
            .body("data.collaborations", hasSize<Any>(10))
            .body("data.hasNext", equalTo(true))
            .body("data.collaborations.brandImageUrl", everyItem(containsString("/file/image/logo/")))

        post("/api/v1/collaborations", """{"filterGroup": {}, "page": 2, "size": 10}""")
            .body("data.collaborations", hasSize<Any>(5))
            .body("data.hasNext", equalTo(false))

        post("/api/v1/collaborations", """{"filterGroup": {}, "page": 3, "size": 10}""")
            .body("data.collaborations", hasSize<Any>(0))
            .body("data.hasNext", equalTo(false))

        // 생략하면 page 0, size 20
        post("/api/v1/collaborations", """{"filterGroup": {}}""")
            .body("data.collaborations", hasSize<Any>(20))
    }

    @Test
    @DisplayName("목록 - size 가 범위를 벗어나면 D-01")
    fun invalidSize() {
        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .contentType(ContentType.JSON)
            .body("""{"filterGroup": {}, "size": 101}""")
            .`when`()
            .post("/api/v1/collaborations")
            .then()
            .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
    }

    @Test
    @DisplayName("목록 - 필터끼리는 AND, 한 필터 안에서는 OR")
    fun filters() {
        post(
            "/api/v1/collaborations",
            """
            {"filterGroup": {
                "brandFilter": {"brands": [{"brandId": 1}, {"brandId": 2}]},
                "statusFilter": {"statuses": [{"type": "ONGOING"}, {"type": "UPCOMING"}]},
                "excludeCollaborationFilter": {"collaborations": [{"collaborationId": 1}]}
            }, "size": 100}
            """,
        )
            .body("data.collaborations", hasSize<Any>(9))
            .body("data.collaborations.brandId", everyItem(isOneOf(1, 2)))
            .body("data.collaborations.status", everyItem(isOneOf("ONGOING", "UPCOMING")))
            .body("data.collaborations.collaborationId", not(hasItem(1)))
    }

    @Test
    @DisplayName("필터 - 현재 목록 안에서 세고 0건인 칩도 내려준다")
    fun filterCounts() {
        val filterGroup = """
            {"brandFilter": {"brands": [{"brandId": 1}, {"brandId": 2}]},
             "statusFilter": {"statuses": [{"type": "ONGOING"}, {"type": "UPCOMING"}]}}
        """

        post("/api/v1/collaborations/filter", """{"filterGroup": $filterGroup}""")
            .body("data.brandFilter.id", equalTo(listOf(1, 2, 3, 4, 5, 8)))
            .body("data.brandFilter.count", equalTo(listOf(5, 5, 0, 0, 0, 0)))
            .body("data.statusFilter.type", equalTo(listOf("ONGOING", "UPCOMING", "END")))
            .body("data.statusFilter.count", equalTo(listOf(9, 1, 0)))

        // 고른 칩들의 count 합 = 목록 건수
        post("/api/v1/collaborations", """{"filterGroup": $filterGroup, "size": 100}""")
            .body("data.collaborations", hasSize<Any>(10))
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
            .body("data.brandImageUrl", endsWith("/file/image/logo/PHOTOISM_LOGO_v2.png"))
            .body(
                "data.collaborationImages[0].imageUrl",
                endsWith("/file/image/collaboration/mock/lovelive-superstar.jpg"),
            )
            .body("data.sourceType", equalTo("INSTAGRAM"))

        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .`when`()
            .get("/api/v1/collaborations/999")
            .then()
            .body("resultCode", equalTo(ResultCode.NOT_FOUND.code))
    }
}
