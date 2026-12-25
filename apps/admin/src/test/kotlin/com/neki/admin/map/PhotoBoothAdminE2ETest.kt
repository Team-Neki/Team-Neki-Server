package com.neki.admin.map

import com.neki.admin.auth.AdminTestSession
import com.neki.core.code.ResultCode
import com.neki.domain.brand.infra.persist.jpa.JpaBrandRepository
import com.neki.domain.brand.models.Brand
import com.neki.domain.map.infra.persist.jpa.JpaManualPhotoBoothRepository
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.user.infra.persist.jpa.JpaUserRepository
import com.neki.domain.user.models.RoleType
import jakarta.servlet.http.Cookie
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.AfterEach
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/**
 * description    : 어드민 전체 부스 목록(tb_photo_booth_enriched)과 수동 등록 지점의 지도 반영 여부 E2E 테스트
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PhotoBoothAdminE2ETest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var brandRepository: JpaBrandRepository

    @Autowired
    lateinit var manualRepository: JpaManualPhotoBoothRepository

    @Autowired
    lateinit var userRepository: JpaUserRepository

    @Autowired
    lateinit var sessions: JdbcIndexedSessionRepository

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    private lateinit var adminCookie: Cookie
    private lateinit var exposed: Brand
    private lateinit var hidden: Brand

    @BeforeEach
    fun setUp() {
        // 삭제된 행은 @SQLRestriction 으로 숨으므로 JPA 대신 SQL 로 전부 지운다
        jdbcTemplate.update("DELETE FROM TB_PHOTO_BOOTH_MANUAL")
        jdbcTemplate.update("DELETE FROM TB_BRAND")
        exposed = brandRepository.save(Brand(name = "포토그레이", code = "PHOTOGRAY", exposeToMap = true))
        hidden = brandRepository.save(Brand(name = "하루필름", code = "HARUFILM", exposeToMap = false))
        val admin = AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)
        adminCookie = AdminTestSession.login(sessions, admin).cookie
    }

    // 남겨 두면 다른 테스트의 브랜드 삭제가 참조 검사(BRAND_IN_USE)에 걸린다
    @AfterEach
    fun tearDown() {
        jdbcTemplate.update("DELETE FROM tb_photo_booth_enriched")
    }

    /**
     * Workflow 가 적재한 지금 세대 행. enriched 는 Workflow 소유라 엔티티 대신 SQL 로 넣는다.
     * collectedAtOf 를 주면 Workflow 처럼 그 수동 지점의 지금 updated_at 을 collected_at 으로 싣는다
     */
    private fun enriched(
        platform: String,
        idx: String,
        name: String,
        sourceType: String = "COLLECTED",
        point: String? = "POINT(127.0276 37.4979)",
        collectedAtOf: Long? = null,
    ) {
        jdbcTemplate.update(
            "INSERT INTO tb_photo_booth_enriched " +
                "(platform, idx, name, address, location, source_dt, source_type, collected_at) " +
                "VALUES (?, ?, ?, ?, CAST(? AS GEOMETRY), DATE '2026-11-30', ?, " +
                "(SELECT updated_at FROM TB_PHOTO_BOOTH_MANUAL WHERE id = CAST(? AS BIGINT)))",
            platform,
            idx,
            name,
            "서울 $name",
            point?.let { "SRID=4326;$it" },
            sourceType,
            collectedAtOf,
        )
    }

    /** 지점명·platform·idx 순으로 GONE/300, PHOTOGRAY/100, PHOTOGRAY/101, manual-7, manual-x1, HARUFILM/200 */
    private fun seedBooths() {
        val gone: Brand = brandRepository.save(Brand(name = "사라진브랜드", code = "GONE", exposeToMap = true))
        gone.softDelete()
        brandRepository.save(gone)

        enriched("PHOTOGRAY", "101", "포토그레이 강남점")
        enriched("PHOTOGRAY", "100", "포토그레이 강남점")
        enriched("PHOTOGRAY", "manual-7", "포토그레이 수동점", sourceType = "MANUAL")
        enriched("HARUFILM", "200", "하루필름 홍대점", point = null)
        enriched("HARUFILM", "manual-x1", "하루필름 이상한점", sourceType = "MANUAL")
        enriched("GONE", "300", "Gone Store")
    }

    private fun addManualBooth(branchName: String, brandId: Long = exposed.id!!) {
        mockMvc.perform(
            post("/admin/photo-booth/manual").cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"brandId":$brandId,"branchName":"$branchName","address":"서울 강남구",
                        "longitude":127.0276,"latitude":37.4979}""",
                ),
        ).andExpect(status().isCreated)
    }

    @Test
    @DisplayName("전체 부스는 지도 노출·좌표·살아있는 브랜드와 관계없이 지점명·platform·idx 순으로 나온다")
    fun listAllPhotoBooths() {
        seedBooths()

        mockMvc.perform(get("/admin/photo-booth").cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.totalCount").value(6))
            .andExpect(jsonPath("$.data.totalPages").value(1))
            .andExpect(
                jsonPath(
                    "$.data.photoBooths[*].idx",
                ).value(contains("300", "100", "101", "manual-7", "manual-x1", "200")),
            )
            // 브랜드가 삭제됐으면 브랜드 필드는 null 이고 지도에 노출되지 않는다
            .andExpect(jsonPath("$.data.photoBooths[0].platform").value("GONE"))
            .andExpect(jsonPath("$.data.photoBooths[0].brandId").value(nullValue()))
            .andExpect(jsonPath("$.data.photoBooths[0].brandName").value(nullValue()))
            .andExpect(jsonPath("$.data.photoBooths[0].exposedOnMap").value(false))
            .andExpect(jsonPath("$.data.photoBooths[1].platform").value("PHOTOGRAY"))
            .andExpect(jsonPath("$.data.photoBooths[1].brandId").value(exposed.id!!))
            .andExpect(jsonPath("$.data.photoBooths[1].brandName").value("포토그레이"))
            .andExpect(jsonPath("$.data.photoBooths[1].name").value("포토그레이 강남점"))
            .andExpect(jsonPath("$.data.photoBooths[1].address").value("서울 포토그레이 강남점"))
            .andExpect(jsonPath("$.data.photoBooths[1].longitude").value(127.0276))
            .andExpect(jsonPath("$.data.photoBooths[1].latitude").value(37.4979))
            .andExpect(jsonPath("$.data.photoBooths[1].sourceType").value("COLLECTED"))
            .andExpect(jsonPath("$.data.photoBooths[1].exposedOnMap").value(true))
            .andExpect(jsonPath("$.data.photoBooths[1].manualPhotoBoothId").value(nullValue()))
            // 관리자 등록 지점은 idx(manual-<숫자>)의 숫자가 manualPhotoBoothId 다
            .andExpect(jsonPath("$.data.photoBooths[3].sourceType").value("MANUAL"))
            .andExpect(jsonPath("$.data.photoBooths[3].manualPhotoBoothId").value(7))
            .andExpect(jsonPath("$.data.photoBooths[4].sourceType").value("MANUAL"))
            .andExpect(jsonPath("$.data.photoBooths[4].manualPhotoBoothId").value(nullValue()))
            // 지도에 숨긴 브랜드와 좌표 없는 부스도 나온다
            .andExpect(jsonPath("$.data.photoBooths[5].brandId").value(hidden.id!!))
            .andExpect(jsonPath("$.data.photoBooths[5].exposedOnMap").value(false))
            .andExpect(jsonPath("$.data.photoBooths[5].longitude").value(nullValue()))
            .andExpect(jsonPath("$.data.photoBooths[5].latitude").value(nullValue()))
    }

    @Test
    @DisplayName("brandId·keyword·sourceType 으로 거르고 totalCount 는 조건에 맞는 전체 수다")
    fun filterPhotoBooths() {
        seedBooths()

        fun expectIdxs(vararg params: Pair<String, String>, idxs: List<String>) {
            val request = get("/admin/photo-booth").cookie(adminCookie)
            params.forEach { (name, value) -> request.param(name, value) }
            mockMvc.perform(request)
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.totalCount").value(idxs.size))
                .andExpect(jsonPath("$.data.photoBooths[*].idx").value(contains(*idxs.toTypedArray())))
        }

        expectIdxs("brandId" to exposed.id.toString(), idxs = listOf("100", "101", "manual-7"))
        // 앞뒤 공백은 지우고 대소문자는 무시한다
        expectIdxs("keyword" to "  강남 ", idxs = listOf("100", "101"))
        expectIdxs("keyword" to "gone", idxs = listOf("300"))
        expectIdxs("sourceType" to "MANUAL", idxs = listOf("manual-7", "manual-x1"))
        expectIdxs(
            "brandId" to hidden.id.toString(),
            "sourceType" to "COLLECTED",
            idxs = listOf("200"),
        )

        // 공백만 있는 keyword 는 거르지 않는다
        mockMvc.perform(get("/admin/photo-booth").cookie(adminCookie).param("keyword", "   "))
            .andExpect(jsonPath("$.data.totalCount").value(6))
        mockMvc.perform(get("/admin/photo-booth").cookie(adminCookie).param("page", "1").param("size", "2"))
            .andExpect(jsonPath("$.data.totalCount").value(6))
            .andExpect(jsonPath("$.data.totalPages").value(3))
            .andExpect(jsonPath("$.data.photoBooths[*].idx").value(contains("101", "manual-7")))
        mockMvc.perform(get("/admin/photo-booth").cookie(adminCookie).param("sourceType", "LEGACY"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        mockMvc.perform(get("/admin/photo-booth").cookie(adminCookie).param("size", "101"))
            .andExpect(status().isBadRequest)
    }

    @Test
    @DisplayName("수동 지점의 reflectedOnMap 은 마지막 수정 내용이 노출 브랜드·좌표와 함께 enrich 에 MANUAL 로 실렸을 때만 true 다")
    fun reflectedOnMap() {
        addManualBooth("강남역점")
        addManualBooth("홍대점")
        addManualBooth("신촌점")
        addManualBooth("숨김점", brandId = hidden.id!!)
        val booths: List<ManualPhotoBooth> = manualRepository.findAll().sortedBy { it.id }
        val (loaded, pending, edited, hiddenBrand) = booths
        enriched("PHOTOGRAY", "manual-${loaded.id}", "포토그레이 강남역점", sourceType = "MANUAL", collectedAtOf = loaded.id)
        // source_type 이 MANUAL 이 아니면 반영으로 보지 않는다
        enriched("PHOTOGRAY", "manual-${pending.id}", "포토그레이 홍대점", sourceType = "COLLECTED", collectedAtOf = pending.id)
        // 실린 뒤 고치면 다음 enrich 가 새 updated_at 을 실을 때까지 반영되지 않은 것이다
        enriched("PHOTOGRAY", "manual-${edited.id}", "포토그레이 신촌점", sourceType = "MANUAL", collectedAtOf = edited.id)
        mockMvc.perform(
            patch("/admin/photo-booth/manual/{id}", edited.id!!).cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"branchName":"신촌역점"}"""),
        ).andExpect(status().isOk)
        // 지도에 내리지 않는 브랜드의 지점은 실려 있어도 지도에 나오지 않는다
        enriched(
            "HARUFILM",
            "manual-${hiddenBrand.id}",
            "하루필름 숨김점",
            sourceType = "MANUAL",
            collectedAtOf = hiddenBrand.id,
        )

        mockMvc.perform(get("/admin/photo-booth/manual").cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(
                jsonPath("$.data.manualPhotoBooths[*].id")
                    .value(
                        contains(
                            hiddenBrand.id!!.toInt(),
                            edited.id!!.toInt(),
                            pending.id!!.toInt(),
                            loaded.id!!.toInt(),
                        ),
                    ),
            )
            .andExpect(
                jsonPath("$.data.manualPhotoBooths[*].reflectedOnMap").value(contains(false, false, false, true)),
            )

        mockMvc.perform(get("/admin/photo-booth/manual/{id}", loaded.id!!).cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(loaded.id!!))
            .andExpect(jsonPath("$.data.brandId").value(exposed.id!!))
            .andExpect(jsonPath("$.data.branchName").value("강남역점"))
            .andExpect(jsonPath("$.data.address").value("서울 강남구"))
            .andExpect(jsonPath("$.data.phone").value(nullValue()))
            .andExpect(jsonPath("$.data.longitude").value(127.0276))
            .andExpect(jsonPath("$.data.latitude").value(37.4979))
            .andExpect(jsonPath("$.data.createdAt").exists())
            .andExpect(jsonPath("$.data.updatedAt").exists())
            .andExpect(jsonPath("$.data.reflectedOnMap").value(true))
        mockMvc.perform(get("/admin/photo-booth/manual/{id}", pending.id!!).cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.reflectedOnMap").value(false))
        mockMvc.perform(get("/admin/photo-booth/manual/{id}", edited.id!!).cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.reflectedOnMap").value(false))
    }

    @Test
    @DisplayName("수동 지점 단건 조회는 없거나 삭제된 지점이면 400 D-04 다")
    fun getMissingOrDeletedManualBooth() {
        addManualBooth("강남역점")
        val booth: ManualPhotoBooth = manualRepository.findAll().single()
        mockMvc.perform(delete("/admin/photo-booth/manual/{id}", booth.id!!).cookie(adminCookie))
            .andExpect(status().isOk)

        listOf(booth.id!!, 99999L).forEach { id ->
            mockMvc.perform(get("/admin/photo-booth/manual/{id}", id).cookie(adminCookie))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
        }
    }
}
