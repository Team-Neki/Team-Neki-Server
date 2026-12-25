package com.neki.api.e2e.map

import com.neki.core.api.dto.BaseResponse
import com.neki.core.code.ResultCode
import com.neki.domain.map.client.BrandClient
import com.neki.domain.map.infra.persist.jpa.PhotoBoothQueryRepository
import com.neki.domain.map.models.MapBrands
import com.neki.domain.user.models.User
import io.restassured.RestAssured
import io.restassured.http.ContentType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles

/**
 * fileName       : GetBrandE2ETest
 * author         : darren
 * date           : 2026. 1. 21.
 * description    : 브랜드 조회 E2E 테스트
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GetBrandE2ETest : MapE2ETestBase() {

    @Autowired
    private lateinit var photoBooths: PhotoBoothQueryRepository

    @Autowired
    private lateinit var brandClient: BrandClient

    @LocalServerPort
    private var port: Int = 0

    private lateinit var accessToken: String
    private lateinit var testUser: User

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"

        val (user, token) = createTestUserAndToken()
        testUser = user
        accessToken = token
    }

    @Test
    @DisplayName("브랜드가 없을 때 빈 목록을 반환한다")
    fun givenNoBrands_whenGetBrand_thenReturnsEmptyList() {
        // Given: 브랜드가 없는 상태

        // When: 브랜드 조회 API 호출
        val response = RestAssured.given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $accessToken")
            .`when`()
            .get("/api/photo-booths/brand")
            .then()
            .extract()

        // Then: 성공 응답 및 빈 목록 검증
        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value())

        val baseResponse = response.`as`(BaseResponse::class.java)
        assertThat(baseResponse.resultCode).isEqualTo(ResultCode.SUCCESS.code)
    }

    @Test
    @DisplayName("브랜드가 있을 때 모든 브랜드 목록을 반환한다")
    fun givenExistingBrands_whenGetBrand_thenReturnsAllBrands() {
        // Given: 복수의 브랜드 생성
        createBrand("포토이즘", "PHOTOISM")
        createBrand("인생네컷", "LIFEFOURCUTS")
        createBrand("포토그레이", "PHOTOGRAY")

        // When: 브랜드 조회 API 호출
        val response = RestAssured.given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $accessToken")
            .`when`()
            .get("/api/photo-booths/brand")
            .then()
            .extract()

        // Then: 성공 응답 검증
        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value())

        val baseResponse = response.`as`(BaseResponse::class.java)
        assertThat(baseResponse.resultCode).isEqualTo(ResultCode.SUCCESS.code)
    }

    @Test
    fun hiddenBrandIsAbsentFromMapBrandsAndBooths() {
        createBrand("포토이즘", "PHOTOISM")
        val hidden = createBrand("숨긴 브랜드", "HIDDEN", exposeToMap = false)
        val key = createEnrichedPhotoBooth(hidden, "hidden-1", "숨긴 지점")

        val response = RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .`when`().get("/api/photo-booths/brand")
            .then().statusCode(200).extract()

        assertThat(response.jsonPath().getList<Any>("data")).hasSize(1)

        val visibleBrands: MapBrands = brandClient.findVisibleBrands()
        assertThat(visibleBrands.covers(key)).isFalse()
        assertThat(photoBooths.findByKeys(listOf(key), visibleBrands)).isEmpty()
    }
}
