package com.neki.api.e2e.map

import com.neki.core.code.ResultCode
import com.neki.domain.brand.models.Brand
import com.neki.domain.map.models.PhotoBoothKey
import io.restassured.RestAssured
import io.restassured.http.ContentType
import io.restassured.response.ValidatableResponse
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.everyItem
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles

/**
 * fileName       : GetPolygonPhotoBoothsV2E2ETest
 * author         : koo
 * date           : 2026. 12. 14.
 * description    : 다각형 영역 내 포토부스 조회 V2 E2E 테스트. 목록 순서와 userLocation 기준 거리를 본다
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GetPolygonPhotoBoothsV2E2ETest : MapE2ETestBase() {

    @LocalServerPort
    private var port: Int = 0

    private lateinit var accessToken: String

    private lateinit var lifeSeolleung: PhotoBoothKey
    private lateinit var lifeSinsa: PhotoBoothKey
    private lateinit var photoismGangnam: PhotoBoothKey
    private lateinit var photoismYeoksam: PhotoBoothKey
    private lateinit var haruSinsa: PhotoBoothKey

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"
        accessToken = createTestUserAndToken().second

        val life: Brand = createBrand("인생네컷", "LIFEFOURCUTS")
        val photoism: Brand = createBrand("포토이즘", "PHOTOISM")
        val haru: Brand = createBrand("하루필름", "HARUFILM")

        // 경도 127.03 에 둘, 127.05 에 둘, 127.07 에 하나. 위도는 모두 37.5
        haruSinsa = createEnrichedPhotoBooth(haru, "a", "하루필름 신사점", 127.03, 37.5)
        lifeSinsa = createEnrichedPhotoBooth(life, "d", "인생네컷 신사점", 127.03, 37.5)
        photoismYeoksam = createEnrichedPhotoBooth(photoism, "y", "포토이즘 역삼점", 127.05, 37.5)
        photoismGangnam = createEnrichedPhotoBooth(photoism, "g", "포토이즘 강남점", 127.05, 37.5)
        lifeSeolleung = createEnrichedPhotoBooth(life, "c", "인생네컷 선릉점", 127.07, 37.5)
    }

    private fun postPolygon(userLocation: Map<String, Double?>? = null): ValidatableResponse {
        val body: MutableMap<String, Any> = mutableMapOf(
            "coordinates" to listOf(
                mapOf("longitude" to 127.0, "latitude" to 37.45),
                mapOf("longitude" to 127.1, "latitude" to 37.45),
                mapOf("longitude" to 127.1, "latitude" to 37.55),
                mapOf("longitude" to 127.0, "latitude" to 37.55),
                mapOf("longitude" to 127.0, "latitude" to 37.45),
            ),
        )
        userLocation?.let { body["userLocation"] = it }

        return RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .contentType(ContentType.JSON)
            .body(body)
            .`when`()
            .post("/api/v2/photo-booths/polygon")
            .then()
    }

    @Test
    @DisplayName("userLocation 이 없으면 브랜드명, 지점명 순으로 반환하고 distance 는 null 이다")
    fun givenNoUserLocation_whenPost_thenOrderedByBrandAndBranchName() {
        postPolygon()
            .statusCode(HttpStatus.OK.value())
            .body("resultCode", equalTo(ResultCode.SUCCESS.code))
            .body(
                "data.items.id",
                contains(
                    lifeSeolleung.toBoothId(),
                    lifeSinsa.toBoothId(),
                    photoismGangnam.toBoothId(),
                    photoismYeoksam.toBoothId(),
                    haruSinsa.toBoothId(),
                ),
            )
            .body("data.items.distance", everyItem(nullValue()))
    }

    @Test
    @DisplayName("userLocation 이 있으면 가까운 순이고, 거리가 같으면 브랜드명, 지점명 순이다")
    fun givenUserLocation_whenPost_thenOrderedByDistanceThenBrandAndBranchName() {
        postPolygon(mapOf("longitude" to 127.03, "latitude" to 37.5))
            .statusCode(HttpStatus.OK.value())
            .body(
                "data.items.id",
                contains(
                    lifeSinsa.toBoothId(),
                    haruSinsa.toBoothId(),
                    photoismGangnam.toBoothId(),
                    photoismYeoksam.toBoothId(),
                    lifeSeolleung.toBoothId(),
                ),
            )
            .body("data.items.distance", contains(0, 0, 1764, 1764, 3529))
    }

    @Test
    @DisplayName("userLocation 의 위도가 없으면 D-01 을 반환한다")
    fun givenUserLocationWithoutLatitude_whenPost_thenInvalidParameter() {
        postPolygon(mapOf("longitude" to 127.03, "latitude" to null))
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
    }
}
