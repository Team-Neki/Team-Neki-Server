package com.neki.api.e2e.map

import com.neki.domain.brand.models.Brand
import com.neki.domain.map.models.PhotoBoothKey
import io.restassured.RestAssured
import io.restassured.http.ContentType
import io.restassured.response.ValidatableResponse
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.empty
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles

/**
 * fileName       : GetPhotoBoothsByBrandV2E2ETest
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 다각형·기준점 부스 조회 V2 가 노출 브랜드의 부스만, brandIds 로 고른 브랜드만 돌려주는지 본다
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GetPhotoBoothsByBrandV2E2ETest : MapE2ETestBase() {

    @LocalServerPort
    private var port: Int = 0

    private lateinit var accessToken: String

    private lateinit var photoism: Brand
    private lateinit var hidden: Brand

    private lateinit var lifeBooth: PhotoBoothKey
    private lateinit var photoismBooth: PhotoBoothKey

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"
        accessToken = createTestUserAndToken().second

        val life: Brand = createBrand("인생네컷", "LIFEFOURCUTS")
        photoism = createBrand("포토이즘", "PHOTOISM")
        hidden = createBrand("숨긴 브랜드", "HIDDEN", exposeToMap = false)

        // 기준점(127.03, 37.5)에서 인생네컷, 숨긴 브랜드, 포토이즘 순으로 가깝다
        lifeBooth = createEnrichedPhotoBooth(life, "l", "인생네컷 신사점", 127.030, 37.5)
        createEnrichedPhotoBooth(hidden, "h", "숨긴 지점", 127.031, 37.5)
        photoismBooth = createEnrichedPhotoBooth(photoism, "p", "포토이즘 신사점", 127.032, 37.5)
    }

    private fun post(path: String, body: Map<String, Any>, brandIds: List<Long>?): ValidatableResponse =
        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .contentType(ContentType.JSON)
            .body(if (brandIds == null) body else body + ("brandIds" to brandIds))
            .`when`()
            .post("/api/v2/photo-booths/$path")
            .then()
            .statusCode(HttpStatus.OK.value())

    private fun postPoint(brandIds: List<Long>? = null): ValidatableResponse =
        post("point", mapOf("longitude" to 127.03, "latitude" to 37.5, "radiusInMeters" to 1000), brandIds)

    private fun postPolygon(brandIds: List<Long>? = null): ValidatableResponse = post(
        "polygon",
        mapOf(
            "coordinates" to listOf(
                mapOf("longitude" to 127.0, "latitude" to 37.45),
                mapOf("longitude" to 127.1, "latitude" to 37.45),
                mapOf("longitude" to 127.1, "latitude" to 37.55),
                mapOf("longitude" to 127.0, "latitude" to 37.55),
                mapOf("longitude" to 127.0, "latitude" to 37.45),
            ),
        ),
        brandIds,
    )

    @Test
    @DisplayName("기준점 조회는 노출 브랜드의 부스를 브랜드 이름과 함께 가까운 순으로 반환한다")
    fun point() {
        postPoint()
            .body("data.items.id", contains(lifeBooth.toBoothId(), photoismBooth.toBoothId()))
            .body("data.items.brandName", contains("인생네컷", "포토이즘"))
    }

    @Test
    @DisplayName("기준점 조회는 brandIds 로 고른 브랜드만 반환하고, 숨긴 브랜드를 골라도 나오지 않는다")
    fun pointByBrand() {
        postPoint(listOf(photoism.id!!, hidden.id!!)).body("data.items.id", contains(photoismBooth.toBoothId()))
        postPoint(listOf(hidden.id!!)).body("data.items", empty<Any>())
        postPoint(emptyList()).body("data.items.id", contains(lifeBooth.toBoothId(), photoismBooth.toBoothId()))
    }

    @Test
    @DisplayName("다각형 조회도 brandIds 로 고른 노출 브랜드만 반환한다")
    fun polygonByBrand() {
        postPolygon().body("data.items.id", contains(lifeBooth.toBoothId(), photoismBooth.toBoothId()))
        postPolygon(listOf(photoism.id!!, hidden.id!!)).body("data.items.id", contains(photoismBooth.toBoothId()))
        postPolygon(listOf(hidden.id!!)).body("data.items", empty<Any>())
    }
}
