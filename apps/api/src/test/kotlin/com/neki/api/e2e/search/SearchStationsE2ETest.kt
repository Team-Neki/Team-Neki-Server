package com.neki.api.e2e.search

import com.neki.core.code.ResultCode
import com.neki.domain.brand.models.Brand
import io.restassured.RestAssured
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles

/**
 * fileName       : SearchStationsE2ETest
 * author         : darren
 * date           : 2026. 9. 25.
 * description    : GET /api/search/completion/stations E2E 테스트
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SearchStationsE2ETest : SearchE2ETestBase() {

    @LocalServerPort
    private var port: Int = 0

    private lateinit var accessToken: String

    private lateinit var photoGray: Brand

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"

        val (_, token) = createTestUserAndToken()
        accessToken = token

        photoGray = createBrand("포토그레이", "PHOTOGRAY")

        // tb_subway_station 의 실제 행. 같은 역이 노선마다 따로 있다.
        createSubwayStation("강남", "신분당선", 127.0278, 37.4966)
        createSubwayStation("강남", "2호선", 127.0276, 37.4979)
        createSubwayStation("강남구청", "분당선", 127.0412, 37.5172)
        createSubwayStation("강남구청", "7호선", 127.0411, 37.5170)
        createSubwayStation("강남대", "에버라인", 127.1339, 37.2702)
        createSubwayStation("역삼", "2호선", 127.0364, 37.5006)
        createSubwayStation("북구청 (대구iM뱅크파크)", "대구 도시철도 3호선", 128.5829, 35.8853)

        // 검색어의 브랜드 낱말 빼기와 filterGroup 은 검색 색인에 있는 브랜드(NER 사전)를 본다
        createIndexedBooth(photoGray, "g1", "강남점", 127.0277, 37.4980, emptyList())
        queryUnderstandingService.reloadDictionary()
    }

    private fun get(vararg params: Pair<String, Any>) = RestAssured.given()
        .header("Authorization", "Bearer $accessToken")
        .queryParams(params.toMap())
        .`when`()
        .get("/api/search/completion/stations")
        .then()

    @Nested
    @DisplayName("성공 케이스")
    inner class SuccessTests {

        @Test
        @DisplayName("한 역이 노선 수만큼 나오고 `역명역 노선명` 으로 정렬돼 내려간다")
        fun givenKeyword_whenSearch_thenReturnsOneRowPerLine() {
            get("keyword" to "강남")
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.totalCount", equalTo(5))
                .body("data.hasNext", equalTo(false))
                .body("data.items[0].keyword", equalTo("강남역 2호선"))
                .body("data.items[1].keyword", equalTo("강남역 신분당선"))
                .body("data.items[2].keyword", equalTo("강남구청역 7호선"))
                .body("data.items[3].keyword", equalTo("강남구청역 분당선"))
                .body("data.items[4].keyword", equalTo("강남대역 에버라인"))
        }

        @Test
        @DisplayName("위치를 주면 각 역까지의 거리를 km 로, 소수 둘째 자리에서 반올림해 내려준다")
        fun givenUserLocation_whenSearch_thenReturnsDistanceKm() {
            // 가까운 순 정렬은 PostgreSQL 전용이라 H2 에서는 역명, 노선명 순으로 나온다. 이 위치에서는 두 순서가 같다
            get("keyword" to "강남", "latitude" to 37.4979, "longitude" to 127.0276)
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(5))
                .body("data.items[0].keyword", equalTo("강남역 2호선"))
                .body("data.items[0].distanceKm", equalTo(0.0f))
                .body("data.items[1].keyword", equalTo("강남역 신분당선"))
                .body("data.items[1].distanceKm", equalTo(0.1f))
                .body("data.items[2].distanceKm", equalTo(2.4f))
                .body("data.items[3].distanceKm", equalTo(2.5f))
                .body("data.items[4].keyword", equalTo("강남대역 에버라인"))
                .body("data.items[4].distanceKm", equalTo(27.0f))
        }

        @Test
        @DisplayName("위치를 안 주면 거리는 null 이다")
        fun givenNoUserLocation_whenSearch_thenDistanceIsNull() {
            get("keyword" to "강남")
                .statusCode(HttpStatus.OK.value())
                .body("data.items[0].distanceKm", nullValue())
        }

        @Test
        @DisplayName("부스 탭과 같은 검색어에서 브랜드 낱말은 빼고 찾는다")
        fun givenKeywordWithBrandWord_whenSearch_thenIgnoresBrandWord() {
            get("keyword" to "강남 포토그레이")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(5))
                .body("data.items[0].keyword", equalTo("강남역 2호선"))

            get("keyword" to "포토그레이 강남역 2호선")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].keyword", equalTo("강남역 2호선"))
        }

        @Test
        @DisplayName("검색어에 브랜드가 없으면 기본 filterGroup 을 내려준다")
        fun givenKeywordWithoutBrand_whenSearch_thenReturnsDefaultFilterGroup() {
            get("keyword" to "강남")
                .statusCode(HttpStatus.OK.value())
                .body("data.filterGroup.brandFilter.brands", empty<Any>())
                .body("data.filterGroup.sortFilter.type", equalTo("DEFAULT"))
        }

        @Test
        @DisplayName("검색어에 브랜드가 있으면 역 검색에서 뺀 그 브랜드를 건 filterGroup 을 내려준다")
        fun givenKeywordWithBrand_whenSearch_thenReturnsBrandFilterGroup() {
            listOf("강남 포토그레이", "포토그레이 강남역 2호선").forEach { keyword ->
                get("keyword" to keyword)
                    .statusCode(HttpStatus.OK.value())
                    .body("data.filterGroup.brandFilter.brands.brandId", contains(photoGray.id!!.toInt()))
                    .body("data.filterGroup.sortFilter.type", equalTo("DEFAULT"))
            }
        }

        @Test
        @DisplayName("숨긴 브랜드의 이름은 역 검색에서 빼되 브랜드 필터에는 넣지 않는다")
        fun givenHiddenBrand_whenSearch_thenReturnsStationWithoutHiddenBrandFilter() {
            photoGray.exposeToMap = false
            brandRepository.saveAndFlush(photoGray)

            get("keyword" to "강남 포토그레이")
                .statusCode(HttpStatus.OK.value())
                .body("data.items[0].keyword", equalTo("강남역 2호선"))
                .body("data.filterGroup.brandFilter.brands", empty<Any>())
        }

        @Test
        @DisplayName("브랜드 이름 일부만 적으면 브랜드로 보지 않는다")
        fun givenBrandPrefix_whenSearch_thenReturnsDefaultFilterGroup() {
            get("keyword" to "강남 포토그")
                .statusCode(HttpStatus.OK.value())
                .body("data.filterGroup.brandFilter.brands", empty<Any>())
        }

        @Test
        @DisplayName("`역` 을 붙여 검색해도 같은 결과다")
        fun givenKeywordWithStationSuffix_whenSearch_thenReturnsSameResult() {
            get("keyword" to "강남역")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(5))
                .body("data.items[0].keyword", equalTo("강남역 2호선"))
        }

        @Test
        @DisplayName("접두가 아니면 걸리지 않는다")
        fun givenNonPrefixKeyword_whenSearch_thenReturnsEmptyList() {
            get("keyword" to "구청")
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", empty<Any>())
                .body("data.totalCount", equalTo(0))
        }

        @Test
        @DisplayName("역명을 다 입력하면 그 역의 노선만 나온다")
        fun givenFullStationName_whenSearch_thenReturnsOnlyItsLines() {
            get("keyword" to "강남구청")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(2))
                .body("data.items[0].keyword", equalTo("강남구청역 7호선"))
                .body("data.items[1].keyword", equalTo("강남구청역 분당선"))
        }

        @Test
        @DisplayName("1자 검색은 빈 결과다")
        fun givenSingleCharKeyword_whenSearch_thenReturnsEmptyList() {
            listOf("강", "역").forEach { keyword ->
                get("keyword" to keyword)
                    .statusCode(HttpStatus.OK.value())
                    .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                    .body("data.items", empty<Any>())
                    .body("data.totalCount", equalTo(0))
                    .body("data.hasNext", equalTo(false))
            }
        }

        @Test
        @DisplayName("`역` 으로 시작하는 역도 `역` 을 붙여 찾을 수 있다")
        fun givenStationStartingWithSuffixAndSuffix_whenSearch_thenReturnsStation() {
            get("keyword" to "역삼역")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].keyword", equalTo("역삼역 2호선"))
        }

        @Test
        @DisplayName("노선명까지 적으면 그 노선만 나온다")
        fun givenKeywordWithLineName_whenSearch_thenReturnsThatLine() {
            get("keyword" to "강남역 2호선")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].keyword", equalTo("강남역 2호선"))
        }

        @Test
        @DisplayName("`역` 없이 노선명 접두만 적어도 된다")
        fun givenKeywordWithLinePrefixWithoutSuffix_whenSearch_thenReturnsThatLine() {
            get("keyword" to "강남 신분당")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].keyword", equalTo("강남역 신분당선"))

            get("keyword" to "강남구청역 7")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].keyword", equalTo("강남구청역 7호선"))
        }

        @Test
        @DisplayName("연속 공백은 한 칸으로 보고 찾는다")
        fun givenKeywordWithRepeatedSpaces_whenSearch_thenCollapsesSpaces() {
            get("keyword" to "강남역   2호선")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].keyword", equalTo("강남역 2호선"))
        }

        @Test
        @DisplayName("역명과 노선명에 공백이 있어도 찾는다")
        fun givenNamesWithSpaces_whenSearch_thenReturnsStation() {
            get("keyword" to "북구청 (대구")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].keyword", equalTo("북구청 (대구iM뱅크파크)역 대구 도시철도 3호선"))

            get("keyword" to "북구청 (대구iM뱅크파크)역 대구 도시")
                .statusCode(HttpStatus.OK.value())
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].keyword", equalTo("북구청 (대구iM뱅크파크)역 대구 도시철도 3호선"))
        }

        @Test
        @DisplayName("LIKE 와일드카드는 글자 그대로 찾는다")
        fun givenWildcardKeyword_whenSearch_thenMatchesLiterally() {
            get("keyword" to "%")
                .statusCode(HttpStatus.OK.value())
                .body("data.items", empty<Any>())
                .body("data.totalCount", equalTo(0))
        }

        @Test
        @DisplayName("페이징 - 첫 페이지는 hasNext 가 true 이고 totalCount 는 전체 건수다")
        fun givenFirstPage_whenSearch_thenHasNextIsTrueAndTotalCountIsWhole() {
            get("keyword" to "강남", "page" to 0, "size" to 2)
                .statusCode(HttpStatus.OK.value())
                .body("data.items.size()", equalTo(2))
                .body("data.hasNext", equalTo(true))
                .body("data.totalCount", equalTo(5))
        }

        @Test
        @DisplayName("페이징 - 마지막 페이지는 hasNext 가 false 다")
        fun givenLastPage_whenSearch_thenHasNextIsFalse() {
            get("keyword" to "강남", "page" to 2, "size" to 2)
                .statusCode(HttpStatus.OK.value())
                .body("data.items.size()", equalTo(1))
                .body("data.hasNext", equalTo(false))
                .body("data.items[0].keyword", equalTo("강남대역 에버라인"))
        }
    }

    @Nested
    @DisplayName("실패 케이스")
    inner class FailureTests {

        @Test
        @DisplayName("공백뿐인 검색어 - D-01")
        fun givenBlankKeyword_whenSearch_thenReturnsInvalidParameter() {
            get("keyword" to " ")
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
        }

        @Test
        @DisplayName("위도와 경도를 바꿔 보내 위도가 범위를 벗어남 - D-01")
        fun givenSwappedCoordinates_whenSearch_thenReturnsInvalidParameter() {
            get("keyword" to "강남", "latitude" to 127.0276, "longitude" to 37.4979)
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
        }

        @Test
        @DisplayName("위도와 경도 중 하나만 줌 - D-01")
        fun givenOnlyLongitude_whenSearch_thenReturnsInvalidParameter() {
            get("keyword" to "강남", "longitude" to 127.0276)
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
        }

        @Test
        @DisplayName("size 가 범위를 벗어남 - D-01")
        fun givenSizeOutOfRange_whenSearch_thenReturnsInvalidParameter() {
            get("keyword" to "강남", "size" to 0)
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
        }

        @Test
        @DisplayName("page 가 너무 커서 page * size 가 Int 를 넘음 - D-14")
        fun givenOverflowingPage_whenSearch_thenReturnsInvalidPagination() {
            get("keyword" to "강남", "page" to Int.MAX_VALUE, "size" to 100)
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .body("resultCode", equalTo(ResultCode.INVALID_PAGINATION.code))
        }

        @Test
        @DisplayName("토큰 없음 - 403")
        fun givenNoToken_whenSearch_thenReturnsForbidden() {
            RestAssured.given()
                .queryParam("keyword", "강남")
                .`when`()
                .get("/api/search/completion/stations")
                .then()
                .statusCode(HttpStatus.FORBIDDEN.value())
                .body("resultCode", equalTo(ResultCode.MISSING_TOKEN_ERROR.code))
        }
    }
}
