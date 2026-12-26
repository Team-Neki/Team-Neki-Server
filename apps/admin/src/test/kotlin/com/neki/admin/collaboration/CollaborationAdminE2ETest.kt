package com.neki.admin.collaboration

import com.neki.admin.auth.AdminTestSession
import com.neki.core.code.ResultCode
import com.neki.domain.collaboration.infra.persist.jpa.JpaCollaborationImageRepository
import com.neki.domain.collaboration.infra.persist.jpa.JpaCollaborationRepository
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationImage
import com.neki.domain.collaboration.models.CollaborationImageId
import com.neki.domain.collaboration.models.CollaborationSourceType
import com.neki.domain.map.infra.persist.jpa.JpaBrandRepository
import com.neki.domain.map.models.Brand
import com.neki.domain.user.infra.persist.jpa.JpaUserRepository
import com.neki.domain.user.models.RoleType
import jakarta.servlet.http.Cookie
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.session.jdbc.JdbcIndexedSessionRepository
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDate

/** 어드민 콜라보 목록·상세·관리자 값 저장 E2E 테스트 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CollaborationAdminE2ETest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var brandRepository: JpaBrandRepository

    @Autowired
    lateinit var collaborationRepository: JpaCollaborationRepository

    @Autowired
    lateinit var imageRepository: JpaCollaborationImageRepository

    @Autowired
    lateinit var userRepository: JpaUserRepository

    @Autowired
    lateinit var sessions: JdbcIndexedSessionRepository

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    private val today: LocalDate = Collaboration.today()
    private lateinit var adminCookie: Cookie
    private lateinit var photoism: Brand
    private lateinit var haruFilm: Brand

    @BeforeEach
    fun setUp() {
        imageRepository.deleteAll()
        collaborationRepository.deleteAll()
        jdbcTemplate.update("DELETE FROM TB_PHOTO_BOOTH_MANUAL")
        jdbcTemplate.update("DELETE FROM TB_BRAND")
        photoism = brandRepository.save(Brand(name = "포토이즘", code = "PHOTOISM", exposeToMap = true))
        haruFilm = brandRepository.save(Brand(name = "하루필름", code = "HARUFILM", exposeToMap = false))
        val admin = AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)
        adminCookie = AdminTestSession.login(sessions, admin).cookie
    }

    /** Workflow enrich 가 넣은 행 */
    private fun collected(
        id: Long,
        brand: Brand = photoism,
        title: String? = "콜라보 $id",
        excerpt: String? = "본문 $id",
        end: LocalDate? = today.plusDays(3),
        published: LocalDate? = today,
    ) {
        collaborationRepository.save(
            Collaboration(
                id = id,
                brandId = brand.id!!,
                sourceType = CollaborationSourceType.INSTAGRAM,
                sourceUrl = "https://www.instagram.com/p/$id/",
                title = title,
                excerpt = excerpt,
                startOn = today,
                endOn = end,
                publishedOn = published,
                firstObservedAt = today.atTime(4, 0),
                createdAt = today.atTime(4, 30),
            ),
        )
        listOf(1, 0).forEach { order ->
            imageRepository.save(CollaborationImage(CollaborationImageId(id, order), "collaboration/$id-$order.webp"))
        }
    }

    private fun list(vararg params: Pair<String, String>): ResultActions = mockMvc.perform(
        get("/admin/collaboration").cookie(adminCookie).apply {
            params.forEach { (name, value) -> param(name, value) }
        },
    )

    private fun detail(id: Long): ResultActions =
        mockMvc.perform(get("/admin/collaboration/{id}", id).cookie(adminCookie))

    private fun save(id: Long, body: String): ResultActions = mockMvc.perform(
        put("/admin/collaboration/{id}", id).cookie(adminCookie).contentType(MediaType.APPLICATION_JSON).content(body),
    )

    private fun expectIds(vararg params: Pair<String, String>, ids: List<Int>) {
        list(*params).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.totalCount").value(ids.size))
            .andExpect(
                jsonPath(
                    "$.data.collaborations[*].id",
                ).value(if (ids.isEmpty()) empty<Int>() else contains(*ids.toTypedArray())),
            )
    }

    @Test
    @DisplayName("목록은 게시일 최신순이고 숨긴 콜라보도 나오며, 게시일을 모르는 콜라보는 뒤에 온다")
    fun listCollaborations() {
        collected(1, published = null)
        collected(2, published = today.minusDays(1), end = today.minusDays(1))
        collected(3)
        save(3, """{"hidden":true}""").andExpect(status().isOk)

        list().andExpect(status().isOk)
            .andExpect(jsonPath("$.data.totalCount").value(3))
            .andExpect(jsonPath("$.data.totalPages").value(1))
            .andExpect(jsonPath("$.data.collaborations[*].id").value(contains(3, 2, 1)))
            .andExpect(jsonPath("$.data.collaborations[*].hidden").value(contains(true, false, false)))
            .andExpect(jsonPath("$.data.collaborations[*].status").value(contains("ONGOING", "END", "ONGOING")))
            .andExpect(jsonPath("$.data.collaborations[0].brandName").value("포토이즘"))
            .andExpect(jsonPath("$.data.collaborations[0].title").value("콜라보 3"))
            .andExpect(jsonPath("$.data.collaborations[0].sourceUrl").value("https://www.instagram.com/p/3/"))
            // 숨기기만 한 것은 고친 것으로 보지 않는다
            .andExpect(jsonPath("$.data.collaborations[0].edited").value(false))
            .andExpect(jsonPath("$.data.collaborations[0].mainImageStorageKey").value("collaboration/3-0.webp"))
        list("page" to "1", "size" to "2")
            .andExpect(jsonPath("$.data.totalPages").value(2))
            .andExpect(jsonPath("$.data.collaborations[*].id").value(contains(1)))
        list("size" to "101").andExpect(status().isBadRequest)
    }

    @Test
    @DisplayName("brandId·hidden·keyword 로 거르고 keyword 는 앱에 보이는 제목·본문에서 찾는다")
    fun filterCollaborations() {
        collected(1, title = "Zootopia 프레임")
        collected(2, brand = haruFilm, title = null, excerpt = "겨울 한정 zootopia")
        collected(3, title = "주토피아")
        save(3, """{"hidden":true,"title":"산리오"}""").andExpect(status().isOk)

        expectIds("brandId" to haruFilm.id.toString(), ids = listOf(2))
        expectIds("hidden" to "true", ids = listOf(3))
        expectIds("hidden" to "false", ids = listOf(2, 1))
        expectIds("keyword" to " ZOOTOPIA ", ids = listOf(2, 1))
        expectIds("keyword" to "산리오", ids = listOf(3))
        expectIds("keyword" to "  ", ids = listOf(3, 2, 1))
        // 관리자가 고쳐 앱에 보이지 않는 수집 제목으로는 찾지 않는다
        list("keyword" to "주토피아").andExpect(jsonPath("$.data.totalCount").value(0))
    }

    @Test
    @DisplayName("status 는 앱에 보이는 상태로 거르고, brands 는 brandId 를 뺀 조건에 맞는 브랜드만 이름순으로 센다")
    fun filterByStatusAndCountBrands() {
        collected(1)
        collected(2, brand = haruFilm)
        collected(3, brand = haruFilm, end = today.minusDays(1))
        collected(4, end = today.minusDays(1))
        // 수집한 종료일은 지났지만 관리자가 상시로 고쳐 진행 중이다
        save(4, """{"hidden":false,"period":{"startDate":null,"endDate":null}}""").andExpect(status().isOk)

        expectIds("status" to "ONGOING", ids = listOf(4, 2, 1))
        expectIds("status" to "END", ids = listOf(3))
        expectIds("status" to "UPCOMING", "brandId" to haruFilm.id.toString(), ids = emptyList())

        list().andExpect(jsonPath("$.data.brands[*].brandName").value(contains("포토이즘", "하루필름")))
            .andExpect(jsonPath("$.data.brands[*].count").value(contains(2, 2)))
        // 브랜드를 골라도 다른 브랜드 선택지는 남고, 페이지를 넘겨도 같다
        list("status" to "ONGOING", "brandId" to haruFilm.id.toString(), "page" to "1")
            .andExpect(jsonPath("$.data.totalCount").value(1))
            .andExpect(jsonPath("$.data.collaborations").isEmpty)
            .andExpect(jsonPath("$.data.brands[*].brandName").value(contains("포토이즘", "하루필름")))
            .andExpect(jsonPath("$.data.brands[*].count").value(contains(2, 1)))
        // 조건에 맞는 콜라보가 없는 브랜드는 빠진다
        list("status" to "END").andExpect(jsonPath("$.data.brands[*].brandId").value(contains(haruFilm.id!!.toInt())))
        list("status" to "UPCOMING").andExpect(jsonPath("$.data.brands").isEmpty)
        save(1, """{"hidden":false,"period":{"startDate":"${today.plusDays(1)}"}}""").andExpect(status().isOk)
        expectIds("status" to "UPCOMING", ids = listOf(1))
        list("status" to "NOPE").andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
    }

    @Test
    @DisplayName("저장하면 관리자 값만 바뀌고, null 로 저장하면 수집한 값으로 돌아간다")
    fun overrideAndRevert() {
        collected(1, end = today.plusDays(3))

        save(
            1,
            """{"hidden":false,"title":" 고친 제목 ","excerpt":"고친 본문",
                "period":{"startDate":"${today.plusDays(1)}","endDate":null}}""",
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("UPCOMING"))
            .andExpect(jsonPath("$.data.admin.title").value("고친 제목"))
            .andExpect(jsonPath("$.data.admin.excerpt").value("고친 본문"))
            .andExpect(jsonPath("$.data.admin.period.startDate").value(today.plusDays(1).toString()))
            .andExpect(jsonPath("$.data.admin.period.endDate").value(nullValue()))

        detail(1).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.collected.title").value("콜라보 1"))
            .andExpect(jsonPath("$.data.collected.excerpt").value("본문 1"))
            .andExpect(jsonPath("$.data.collected.startDate").value(today.toString()))
            .andExpect(jsonPath("$.data.collected.endDate").value(today.plusDays(3).toString()))
            .andExpect(jsonPath("$.data.admin.title").value("고친 제목"))
            .andExpect(
                jsonPath("$.data.imageStorageKeys")
                    .value(contains("collaboration/1-0.webp", "collaboration/1-1.webp")),
            )
        list().andExpect(jsonPath("$.data.collaborations[0].title").value("고친 제목"))
            .andExpect(jsonPath("$.data.collaborations[0].edited").value(true))
            .andExpect(jsonPath("$.data.collaborations[0].endDate").value(nullValue()))

        save(1, """{"hidden":false,"title":"","period":null}""").andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("ONGOING"))
            .andExpect(jsonPath("$.data.admin.title").value(nullValue()))
            .andExpect(jsonPath("$.data.admin.excerpt").value(nullValue()))
            .andExpect(jsonPath("$.data.admin.period").value(nullValue()))
        list().andExpect(jsonPath("$.data.collaborations[0].title").value("콜라보 1"))
            .andExpect(jsonPath("$.data.collaborations[0].edited").value(false))
    }

    @Test
    @DisplayName("관리자 값을 저장하는 UPDATE 는 Workflow 가 쓰는 컬럼을 덮지 않는다")
    fun doNotOverwriteWorkflowColumns() {
        collected(1)
        val stale: Collaboration = collaborationRepository.findById(1).get()
        // 조회와 저장 사이에 Workflow 가 다시 반영했다
        jdbcTemplate.update("UPDATE tb_collaboration SET title = '새로 수집한 제목' WHERE id = 1")

        stale.overrideByAdmin(hidden = true, title = null, excerpt = null, period = null)
        collaborationRepository.save(stale)

        detail(1).andExpect(jsonPath("$.data.collected.title").value("새로 수집한 제목"))
            .andExpect(jsonPath("$.data.admin.hidden").value(true))
    }

    @Test
    @DisplayName("없는 콜라보는 400 D-04, hidden 누락·긴 제목·뒤집힌 기간은 400 D-01 이고 로그인하지 않으면 401 이다")
    fun rejectInvalidRequests() {
        collected(1)

        listOf(detail(99), save(99, """{"hidden":true}""")).forEach {
            it.andExpect(status().isBadRequest).andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
        }
        listOf(
            """{"title":"제목"}""",
            """{"hidden":false,"title":"${"가".repeat(256)}"}""",
            """{"hidden":false,"period":{"startDate":"$today","endDate":"${today.minusDays(1)}"}}""",
        ).forEach {
            save(1, it).andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        }
        mockMvc.perform(get("/admin/collaboration")).andExpect(status().isUnauthorized)
    }
}
