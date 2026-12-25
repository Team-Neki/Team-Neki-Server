package com.neki.api.e2e.collaboration

import com.neki.api.e2e.E2ETestBase
import com.neki.api.testfixture.aMedia
import com.neki.core.code.ResultCode
import com.neki.domain.map.infra.persist.jpa.JpaBrandRepository
import com.neki.domain.map.models.Brand
import com.neki.domain.media.infra.persist.jpa.JpaMediaRepository
import com.neki.domain.media.models.MediaType
import io.restassured.RestAssured
import io.restassured.http.ContentType
import io.restassured.response.ValidatableResponse
import org.hamcrest.Matchers.endsWith
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.ActiveProfiles
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * fileName       : CollaborationE2ETest
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 API(목록·필터·상세) E2E 테스트. TB_COLLABORATION 에 오늘(KST) 기준 날짜로 시드를 넣는다.
 *
 *   노출되는 콜라보와 기본 정렬 (기준 시작일 = 시작일, 없으면 게시일, 없으면 수집일)
 *     ONGOING  : 9(수집 T-1) 5(관리자 T-2~없음) 1(T-6~T+25) 7(T-7~T+3) 4(게시 T-30)
 *     UPCOMING : 2(T+5~T+35)
 *     END      : 10(T-40~T-1) 3(T-60~T-10)
 *   노출되지 않는 콜라보: 6(숨김) 8(지도 비노출 브랜드) 11(이미지 없음) 12(삭제된 브랜드)
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CollaborationE2ETest : E2ETestBase() {

    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var brandRepository: JpaBrandRepository

    @Autowired
    private lateinit var mediaRepository: JpaMediaRepository

    private lateinit var accessToken: String

    private lateinit var photoism: Brand

    private lateinit var lifeFourCuts: Brand

    private val today: LocalDate = LocalDate.now(ZoneId.of("Asia/Seoul"))

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.baseURI = "http://localhost"
        val (user, token) = createTestUserAndToken()
        accessToken = token

        val logo = mediaRepository.save(
            aMedia(id = null, storageKey = "logo/PHOTOISM_LOGO.png", ownerId = user.id!!, mediaType = MediaType.LOGO),
        )
        photoism = brandRepository.save(Brand(name = "포토이즘", code = "PHOTOISM", mediaId = logo.id, exposeToMap = true))
        lifeFourCuts = brandRepository.save(Brand(name = "인생네컷", code = "LIFEFOURCUTS", exposeToMap = true))
        val hiddenBrand = brandRepository.save(Brand(name = "하루필름", code = "HARUFILM", exposeToMap = false))
        val deletedBrand = brandRepository.save(
            Brand(name = "포토그레이", code = "PHOTOGRAY", exposeToMap = true, deletedAt = LocalDateTime.now()),
        )

        val p: Long = photoism.id!!
        val l: Long = lifeFourCuts.id!!
        insert(1, p, startOn = day(-6), endOn = day(25))
        insert(2, p, startOn = day(5), endOn = day(35))
        insert(3, p, startOn = day(-60), endOn = day(-10))
        insert(4, l, startOn = null, endOn = null, publishedOn = day(-30), sourceType = "WEB")
        // enrich 기간대로면 종료지만 관리자 기간(종료일 없음)으로 진행 중
        insert(
            5,
            l,
            startOn = day(-100),
            endOn = day(-50),
            adminPeriodOverride = true,
            adminStartOn = day(-2),
            adminEndOn = null,
        )
        insert(6, l, startOn = day(-1), endOn = null, adminHidden = true)
        insert(
            7,
            p,
            startOn = day(-7),
            endOn = day(3),
            title = "원래 제목",
            excerpt = "원래 본문",
            adminTitle = "관리자 제목",
            adminExcerpt = "관리자 본문",
            imageOrders = listOf(2, 0, 1),
        )
        insert(8, hiddenBrand.id!!, startOn = day(-1), endOn = null)
        insert(9, p, startOn = null, endOn = null, firstObservedAt = day(-1).atTime(10, 0))
        insert(10, l, startOn = day(-40), endOn = day(-1), title = null)
        insert(11, p, startOn = day(-1), endOn = null, imageOrders = emptyList())
        insert(12, deletedBrand.id!!, startOn = day(-1), endOn = null)
    }

    @Test
    @DisplayName("목록 - 진행 중, 진행 예정, 종료 순이고 같은 상태면 시작일 최신 순으로 페이지를 나눈다")
    fun pagination() {
        postCollaborations("""{"filterGroup": {}, "page": 0, "size": 3}""")
            .body("data.collaborations.collaborationId", equalTo(listOf(9, 5, 1)))
            .body("data.hasNext", equalTo(true))
        postCollaborations("""{"filterGroup": {}, "page": 1, "size": 3}""")
            .body("data.collaborations.collaborationId", equalTo(listOf(7, 4, 2)))
            .body("data.hasNext", equalTo(true))
        postCollaborations("""{"filterGroup": {}, "page": 2, "size": 3}""")
            .body("data.collaborations.collaborationId", equalTo(listOf(10, 3)))
            .body("data.hasNext", equalTo(false))
        postCollaborations("""{"filterGroup": {}, "page": 3, "size": 3}""")
            .body("data.collaborations", equalTo(emptyList<Any>()))
            .body("data.hasNext", equalTo(false))
    }

    @Test
    @DisplayName("목록 - 상태와 NEW 는 오늘 기준으로 계산하고, 시작일을 모르면 startDate 는 null")
    fun statusAndIsNew() {
        postCollaborations("""{"filterGroup": {}, "size": 100}""")
            .body(
                "data.collaborations.status",
                equalTo(listOf("ONGOING", "ONGOING", "ONGOING", "ONGOING", "ONGOING", "UPCOMING", "END", "END")),
            )
            // 기준 시작일부터 7일 동안만 NEW. 1 은 6일째, 7 은 7일째
            .body("data.collaborations.isNew", equalTo(listOf(true, true, true, false, false, false, false, false)))
            .body("data.collaborations[0].startDate", nullValue())
            .body("data.collaborations[1].startDate", equalTo("${day(-2)}T00:00:00"))
            .body("data.collaborations[1].endDate", nullValue())
            .body("data.collaborations[2].endDate", equalTo("${day(25)}T23:59:59"))
            // title, admin_title 이 모두 없으면 브랜드 이름
            .body("data.collaborations[6].collaborationName", equalTo("인생네컷"))
            .body("data.collaborations[0].brandImageUrl", endsWith("/file/image/logo/PHOTOISM_LOGO.png"))
            .body("data.collaborations[1].brandImageUrl", nullValue())
            .body("data.collaborations[3].collaborationImageUrl", endsWith("/file/image/collaboration/7/0.webp"))
    }

    @Test
    @DisplayName("목록 - size 가 범위를 벗어나면 D-01")
    fun invalidSize() {
        listOf(0, 101).forEach { size ->
            RestAssured.given()
                .header("Authorization", "Bearer $accessToken")
                .contentType(ContentType.JSON)
                .body("""{"filterGroup": {}, "size": $size}""")
                .`when`()
                .post("/api/v1/collaborations")
                .then()
                .body("resultCode", equalTo(ResultCode.INVALID_PARAMETER.code))
        }
    }

    @Test
    @DisplayName("목록 - 필터끼리는 AND, 한 필터 안에서는 OR")
    fun filters() {
        postCollaborations(
            """
            {"filterGroup": {
                "brandFilter": {"brands": [{"brandId": ${photoism.id}}, {"brandId": ${lifeFourCuts.id}}]},
                "statusFilter": {"statuses": [{"type": "ONGOING"}, {"type": "UPCOMING"}]},
                "excludeCollaborationFilter": {"collaborations": [{"collaborationId": 1}]}
            }, "size": 100}
            """,
        )
            .body("data.collaborations.collaborationId", equalTo(listOf(9, 5, 7, 4, 2)))

        postCollaborations(
            """
            {"filterGroup": {
                "brandFilter": {"brands": [{"brandId": ${lifeFourCuts.id}}]},
                "statusFilter": {"statuses": [{"type": "ONGOING"}]}
            }}
            """,
        )
            .body("data.collaborations.collaborationId", equalTo(listOf(5, 4)))

        postCollaborations("""{"filterGroup": {"statusFilter": {"statuses": [{"type": "END"}]}}}""")
            .body("data.collaborations.collaborationId", equalTo(listOf(10, 3)))
    }

    @Test
    @DisplayName("필터 - 현재 목록 안에서 세고 0건인 칩도 내려준다")
    fun filterCounts() {
        postFilter("{}")
            .body("data.brandFilter.id", equalTo(listOf(photoism.id!!.toInt(), lifeFourCuts.id!!.toInt())))
            .body("data.brandFilter.name", equalTo(listOf("포토이즘", "인생네컷")))
            .body("data.brandFilter.count", equalTo(listOf(5, 3)))
            .body("data.statusFilter.type", equalTo(listOf("ONGOING", "UPCOMING", "END")))
            .body("data.statusFilter.count", equalTo(listOf(5, 1, 2)))

        postFilter(
            """
            {"brandFilter": {"brands": [{"brandId": ${photoism.id}}]},
             "statusFilter": {"statuses": [{"type": "ONGOING"}, {"type": "UPCOMING"}]}}
            """,
        )
            .body("data.brandFilter.count", equalTo(listOf(4, 0)))
            .body("data.statusFilter.count", equalTo(listOf(3, 1, 0)))
    }

    @Test
    @DisplayName("상세 - 관리자 제목·본문을 쓰고 이미지는 image_order 순")
    fun detail() {
        getDetail(7)
            .body("resultCode", equalTo(ResultCode.SUCCESS.code))
            .body("data.collaborationName", equalTo("관리자 제목"))
            .body("data.description", equalTo("관리자 본문"))
            .body("data.brandName", equalTo("포토이즘"))
            .body("data.brandImageUrl", endsWith("/file/image/logo/PHOTOISM_LOGO.png"))
            .body("data.collaborationImages.imageUrl[0]", endsWith("/file/image/collaboration/7/0.webp"))
            .body("data.collaborationImages.imageUrl[1]", endsWith("/file/image/collaboration/7/1.webp"))
            .body("data.collaborationImages.imageUrl[2]", endsWith("/file/image/collaboration/7/2.webp"))
            .body("data.status", equalTo("ONGOING"))
            .body("data.startDate", equalTo("${day(-7)}T00:00:00"))
            .body("data.endDate", equalTo("${day(3)}T23:59:59"))
            .body("data.isNew", equalTo(false))
            .body("data.sourceUrl", equalTo("https://www.instagram.com/p/c7/"))
            .body("data.sourceType", equalTo("INSTAGRAM"))
    }

    @Test
    @DisplayName("상세 - 없거나 숨김, 이미지 없음, 비노출·삭제 브랜드면 D-04")
    fun detailNotFound() {
        listOf(6, 8, 11, 12, 999).forEach {
            getDetail(it.toLong()).body("resultCode", equalTo(ResultCode.NOT_FOUND.code))
        }
    }

    private fun day(offset: Long): LocalDate = today.plusDays(offset)

    private fun postCollaborations(body: String): ValidatableResponse = post("/api/v1/collaborations", body)

    private fun postFilter(filterGroup: String): ValidatableResponse =
        post("/api/v1/collaborations/filter", """{"filterGroup": $filterGroup}""")

    private fun post(path: String, body: String): ValidatableResponse = RestAssured.given()
        .header("Authorization", "Bearer $accessToken")
        .contentType(ContentType.JSON)
        .body(body)
        .`when`()
        .post(path)
        .then()
        .statusCode(200)
        .body("resultCode", equalTo(ResultCode.SUCCESS.code))

    private fun getDetail(id: Long): ValidatableResponse = RestAssured.given()
        .header("Authorization", "Bearer $accessToken")
        .`when`()
        .get("/api/v1/collaborations/$id")
        .then()

    private fun insert(
        id: Long,
        brandId: Long,
        startOn: LocalDate?,
        endOn: LocalDate?,
        title: String? = "콜라보 $id",
        excerpt: String? = null,
        publishedOn: LocalDate? = null,
        firstObservedAt: LocalDateTime = day(-200).atStartOfDay(),
        sourceType: String = "INSTAGRAM",
        adminHidden: Boolean = false,
        adminTitle: String? = null,
        adminExcerpt: String? = null,
        adminPeriodOverride: Boolean = false,
        adminStartOn: LocalDate? = null,
        adminEndOn: LocalDate? = null,
        imageOrders: List<Int> = listOf(0),
    ) {
        jdbcTemplate.update(
            """
            INSERT INTO TB_COLLABORATION (
                id, brand_id, source_type, external_id, source_url, excerpt, published_on,
                first_observed_at, source_observed_at, admin_hidden, created_at, updated_at,
                title, start_on, end_on, admin_title, admin_excerpt, admin_period_override, admin_start_on, admin_end_on
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            id,
            brandId,
            sourceType,
            "c$id",
            "https://www.instagram.com/p/c$id/",
            excerpt,
            publishedOn,
            firstObservedAt,
            firstObservedAt,
            adminHidden,
            firstObservedAt,
            firstObservedAt,
            title,
            startOn,
            endOn,
            adminTitle,
            adminExcerpt,
            adminPeriodOverride,
            adminStartOn,
            adminEndOn,
        )
        imageOrders.forEach {
            jdbcTemplate.update(
                "INSERT INTO TB_COLLABORATION_IMAGE (collaboration_id, image_order, storage_key) VALUES (?, ?, ?)",
                id,
                it,
                "collaboration/$id/$it.webp",
            )
        }
    }
}
