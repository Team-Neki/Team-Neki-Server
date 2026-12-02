package com.neki.api.e2e.pose

import com.neki.core.code.ResultCode
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.pose.models.HeadCount
import com.neki.domain.pose.models.PoseRelation
import com.neki.domain.user.models.User
import io.restassured.RestAssured
import org.hamcrest.Matchers.containsInAnyOrder
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles

/**
 * fileName       : GetPosesE2ETest
 * author         : claude
 * date           : 2026. 1. 29.
 * description    : GET /api/poses E2E 테스트
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GetPosesE2ETest : PoseE2ETestBase() {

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

    @Nested
    @DisplayName("성공 케이스")
    inner class SuccessTests {

        @Test
        @DisplayName("포즈 목록 조회 성공 - 전체 포즈 조회 및 imageUrl이 /file/image/ 패턴을 따름")
        fun givenPosesExist_whenGetPoses_thenReturnsPoseListWithFileImageUrl() {
            // given
            val media1 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
            val media2 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
            createPose(userId = testUser.id!!, mediaId = media1.id!!, headCount = HeadCount.ONE)
            createPose(userId = testUser.id!!, mediaId = media2.id!!, headCount = HeadCount.TWO)

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(2))
                .body("data.items[0].imageUrl", startsWith("/file/image/"))
                .body("data.items[1].imageUrl", startsWith("/file/image/"))
        }

        @Test
        @DisplayName("포즈 목록 조회 성공 - 포즈가 없는 경우 빈 목록 반환")
        fun givenNoPoses_whenGetPoses_thenReturnsEmptyList() {
            // given - no poses created

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", empty<Any>())
        }
    }

    @Nested
    @DisplayName("HeadCount 필터링 테스트")
    inner class HeadCountFilterTests {

        @Test
        @DisplayName("포즈 목록 조회 - headCount=ONE 필터링")
        fun givenMultiplePoses_whenGetPosesWithHeadCountOne_thenReturnsFilteredPoses() {
            // given
            val media1 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
            val media2 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
            val media3 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)

            createPose(userId = testUser.id!!, mediaId = media1.id!!, headCount = HeadCount.ONE)
            createPose(userId = testUser.id!!, mediaId = media2.id!!, headCount = HeadCount.TWO)
            createPose(userId = testUser.id!!, mediaId = media3.id!!, headCount = HeadCount.ONE)

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("headCount", "ONE")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(2))
                .body("data.items[0].headCount", equalTo("ONE"))
                .body("data.items[1].headCount", equalTo("ONE"))
        }

        @Test
        @DisplayName("포즈 목록 조회 - headCount=TWO 필터링")
        fun givenMultiplePoses_whenGetPosesWithHeadCountTwo_thenReturnsFilteredPoses() {
            // given
            val media1 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
            val media2 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)

            createPose(userId = testUser.id!!, mediaId = media1.id!!, headCount = HeadCount.ONE)
            createPose(userId = testUser.id!!, mediaId = media2.id!!, headCount = HeadCount.TWO)

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("headCount", "TWO")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(1))
                .body("data.items[0].headCount", equalTo("TWO"))
        }

        @Test
        @DisplayName("포즈 목록 조회 - headCount=FIVE_OR_MORE 필터링")
        fun givenMultiplePoses_whenGetPosesWithHeadCountFiveOrMore_thenReturnsFilteredPoses() {
            // given
            val media1 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
            val media2 = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)

            createPose(userId = testUser.id!!, mediaId = media1.id!!, headCount = HeadCount.ONE)
            createPose(userId = testUser.id!!, mediaId = media2.id!!, headCount = HeadCount.FIVE_OR_MORE)

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("headCount", "FIVE_OR_MORE")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(1))
                .body("data.items[0].headCount", equalTo("FIVE_OR_MORE"))
        }

        @Test
        @DisplayName("포즈 목록 조회 - headCount 필터에 해당하는 포즈가 없는 경우")
        fun givenPosesWithDifferentHeadCount_whenFilterByHeadCount_thenReturnsEmptyList() {
            // given
            val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
            createPose(userId = testUser.id!!, mediaId = media.id!!, headCount = HeadCount.ONE)

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("headCount", "FOUR")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", empty<Any>())
        }
    }

    @Nested
    @DisplayName("페이징 테스트")
    inner class PagingTests {

        @Test
        @DisplayName("포즈 목록 페이징 조회 - 첫 페이지")
        fun givenMultiplePoses_whenGetFirstPage_thenReturnsPagedResults() {
            // given: 3개의 포즈 생성
            repeat(3) {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }

            // when & then: page=0, size=2 조회 시 2개 반환 + hasNext=true
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("page", 0)
                .queryParam("size", 2)
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(2))
                .body("data.hasNext", equalTo(true))
        }

        @Test
        @DisplayName("포즈 목록 페이징 조회 - 마지막 페이지")
        fun givenMultiplePoses_whenGetLastPage_thenReturnsRemainingResults() {
            // given: 3개의 포즈 생성
            repeat(3) {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }

            // when & then: page=1, size=2 조회 시 1개 반환 + hasNext=false
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("page", 1)
                .queryParam("size", 2)
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(1))
                .body("data.hasNext", equalTo(false))
        }

        @Test
        @DisplayName("포즈 목록 페이징 조회 - 기본 파라미터")
        fun givenMultiplePoses_whenGetWithoutPagination_thenReturnsDefaultPageSize() {
            // given: 25개의 포즈 생성 (default size=20보다 많음)
            repeat(25) {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }

            // when & then: 파라미터 없이 조회 시 20개 반환 + hasNext=true
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(20))
                .body("data.hasNext", equalTo(true))
        }
    }

    @Nested
    @DisplayName("정렬 테스트")
    inner class SortingTests {

        @Test
        @DisplayName("포즈 목록 정렬 - sort 를 생략하면 최신순(LATEST)")
        fun givenMultiplePoses_whenGetWithDefaultSort_thenReturnsDescOrder() {
            // given: 순서대로 3개의 포즈 생성 (생성 시간 차이 확보)
            val poses = (1..3).map {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                Thread.sleep(10)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }

            // when & then: 기본 정렬(LATEST)로 조회 시 최신 포즈가 먼저 나옴
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(3))
                .body("data.items[0].poseId", equalTo(poses[2].id!!.toInt()))
                .body("data.items[0].storageKey", equalTo(mediaRepository.findById(poses[2].mediaId).get().storageKey))
                .body("data.items[1].poseId", equalTo(poses[1].id!!.toInt()))
                .body("data.items[2].poseId", equalTo(poses[0].id!!.toInt()))
        }

        @Test
        @DisplayName("포즈 목록 정렬 - sort=OLDEST 면 오래된 순이다")
        fun givenMultiplePoses_whenGetWithOldestSort_thenReturnsOldestFirst() {
            // given: 순서대로 3개의 포즈 생성
            val poses = (1..3).map {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                Thread.sleep(10)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }

            // when & then: OLDEST 면 먼저 만든 포즈가 먼저 나옴
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("sort", "OLDEST")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(3))
                .body("data.items[0].poseId", equalTo(poses[0].id!!.toInt()))
                .body("data.items[1].poseId", equalTo(poses[1].id!!.toInt()))
                .body("data.items[2].poseId", equalTo(poses[2].id!!.toInt()))
        }

        @Test
        @DisplayName("포즈 목록 정렬 - sort=LATEST 는 최신순이다")
        fun givenMultiplePoses_whenGetWithLatestSort_thenReturnsLatestFirst() {
            // given
            val poses = (1..3).map {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                Thread.sleep(10)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("sort", "LATEST")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.items.poseId", equalTo(poses.map { it.id!!.toInt() }.reversed()))
        }

        @Test
        @DisplayName("포즈 목록 정렬 - sort 값이 잘못되면 400 D-01")
        fun givenInvalidSort_whenGetPoses_thenReturnsInvalidParameter() {
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("sort", "POPULAR")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
        }

        @Test
        @DisplayName("포즈 목록 정렬 - 등록 시각이 같으면 포즈 ID 내림차순")
        fun givenSameCreatedAt_whenGetPoses_thenOrderedByIdDesc() {
            // given
            val poses = (1..3).map {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }
            jdbcTemplate.update("UPDATE tb_pose SET created_at = TIMESTAMP '2026-01-01 00:00:00'")

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.items.poseId", equalTo(poses.map { it.id!!.toInt() }.reversed()))
        }

        @Test
        @DisplayName("포즈 목록 정렬 - OLDEST 이고 등록 시각이 같으면 포즈 ID 오름차순")
        fun givenSameCreatedAt_whenGetPosesOldest_thenOrderedByIdAsc() {
            // given
            val poses = (1..3).map {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }
            jdbcTemplate.update("UPDATE tb_pose SET created_at = TIMESTAMP '2026-01-01 00:00:00'")

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("sort", "OLDEST")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.items.poseId", equalTo(poses.map { it.id!!.toInt() }))
        }

        @Test
        @DisplayName("포즈 목록 정렬 - 예전 앱이 보내는 sortOrder=ASC 는 받지 않으므로 최신순이다")
        fun givenMultiplePoses_whenGetWithLegacySortOrder_thenStillReturnsLatestFirst() {
            // given
            val poses = (1..3).map {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                Thread.sleep(10)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }

            // when & then
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("sortOrder", "ASC")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.items.poseId", equalTo(poses.map { it.id!!.toInt() }.reversed()))
        }

        @Test
        @DisplayName("포즈 목록 정렬과 페이징 조합 - LATEST + 첫 페이지")
        fun givenMultiplePoses_whenGetFirstPageWithLatestSort_thenReturnsPagedLatestOrder() {
            // given: 5개의 포즈 생성
            val poses = (1..5).map {
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                Thread.sleep(10)
                createPose(userId = testUser.id!!, mediaId = media.id!!)
            }

            // when & then: page=0, size=2, LATEST 조회 시 최신 2개 반환
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("page", 0)
                .queryParam("size", 2)
                .queryParam("sort", "LATEST")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("resultCode", equalTo(ResultCode.SUCCESS.code))
                .body("data.items", hasSize<Int>(2))
                .body("data.hasNext", equalTo(true))
                .body("data.totalCount", equalTo(5))
                .body("data.items[0].poseId", equalTo(poses[4].id!!.toInt()))
                .body("data.items[1].poseId", equalTo(poses[3].id!!.toInt()))
        }
    }

    @Nested
    @DisplayName("관계(relation) 필터 테스트")
    inner class RelationFilterTests {

        private fun seed(): Map<String, Long> {
            val specs: List<Pair<HeadCount, PoseRelation?>> = listOf(
                HeadCount.TWO to PoseRelation.FRIEND,
                HeadCount.TWO to PoseRelation.COUPLE,
                HeadCount.TWO to PoseRelation.SSUM,
                HeadCount.TWO to null,
                HeadCount.ONE to null,
            )
            return specs.associate { (headCount, relation) ->
                val media = createMedia(ownerId = testUser.id!!, status = MediaStatus.UPLOADED)
                val pose = createPose(
                    userId = testUser.id!!,
                    mediaId = media.id!!,
                    headCount = headCount,
                    relation = relation,
                )
                "${headCount.name}_${relation?.name ?: "NONE"}" to pose.id!!
            }
        }

        @Test
        @DisplayName("headCount=TWO&relation=COUPLE - COUPLE 만 나온다")
        fun twoCouple() {
            val ids = seed()

            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("headCount", "TWO")
                .queryParam("relation", "COUPLE")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.items", hasSize<Int>(1))
                .body("data.totalCount", equalTo(1))
                .body("data.items[0].poseId", equalTo(ids.getValue("TWO_COUPLE").toInt()))
                .body("data.items[0].relation", equalTo("COUPLE"))
        }

        @Test
        @DisplayName("headCount=TWO (relation 없음) - 관계 없는 2인 포즈까지 전부 나온다")
        fun twoAll() {
            seed()

            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("headCount", "TWO")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.items", hasSize<Int>(4))
                .body("data.totalCount", equalTo(4))
                .body("data.items.relation", containsInAnyOrder("FRIEND", "COUPLE", "SSUM", null))
        }

        @Test
        @DisplayName("headCount=ONE&relation=FRIEND - 빈 목록, hasNext=false (400 아님)")
        fun oneFriendEmpty() {
            seed()

            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("headCount", "ONE")
                .queryParam("relation", "FRIEND")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.items", empty<Any>())
                .body("data.hasNext", equalTo(false))
                .body("data.totalCount", equalTo(0))
        }

        @Test
        @DisplayName("relation 만 보내도 거른다 - FRIEND 1건")
        fun relationOnly() {
            seed()

            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("relation", "FRIEND")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.items", hasSize<Int>(1))
                .body("data.items[0].relation", equalTo("FRIEND"))
        }

        @Test
        @DisplayName("relation 값이 잘못되면 400 D-01")
        fun invalidRelation() {
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .queryParam("relation", "LOVER")
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.BAD_REQUEST.value())
                .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
        }

        @Test
        @DisplayName("상세 조회 응답에도 relation 이 실린다")
        fun detailHasRelation() {
            val ids = seed()

            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .`when`()
                .get("/api/poses/${ids.getValue("TWO_SSUM")}")
                .then()
                .statusCode(HttpStatus.OK.value())
                .body("data.relation", equalTo("SSUM"))
        }
    }

    @Nested
    @DisplayName("실패 케이스")
    inner class FailureTests {

        @Test
        @DisplayName("포즈 목록 조회 실패 - 인증 없이 요청")
        fun givenNoAuth_whenGetPoses_thenReturnsForbidden() {
            // when & then
            RestAssured.given()
                .`when`()
                .get("/api/poses")
                .then()
                .statusCode(HttpStatus.FORBIDDEN.value())
        }
    }
}
