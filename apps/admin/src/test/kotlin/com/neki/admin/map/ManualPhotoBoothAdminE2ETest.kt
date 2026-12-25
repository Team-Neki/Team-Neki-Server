package com.neki.admin.map

import com.neki.admin.auth.AdminTestSession
import com.neki.core.code.ResultCode
import com.neki.domain.brand.infra.persist.jpa.JpaBrandRepository
import com.neki.domain.brand.models.Brand
import com.neki.domain.map.infra.persist.jpa.JpaManualPhotoBoothRepository
import com.neki.domain.map.models.ManualPhotoBooth
import com.neki.domain.user.infra.persist.jpa.JpaUserRepository
import com.neki.domain.user.models.RoleType
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.Cookie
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
 * description    : 관리자 수동 등록 지점(TB_PHOTO_BOOTH_MANUAL) CRUD E2E 테스트
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ManualPhotoBoothAdminE2ETest {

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
    private lateinit var brand: Brand

    @BeforeEach
    fun setUp() {
        // @SQLRestriction 은 삭제된 행을 숨기므로 JPA 대신 SQL 로 전부 지운다
        jdbcTemplate.update("DELETE FROM TB_PHOTO_BOOTH_MANUAL")
        jdbcTemplate.update("DELETE FROM tb_photo_booth_search_read")
        jdbcTemplate.update("DELETE FROM tb_photo_booth_search_write")
        brandRepository.deleteAll()
        brand = brandRepository.save(Brand.of("포토그레이", "PHOTOGRAY", 0L, supportAndroidQr = true, supportIosQr = true))
        val admin = AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)
        adminCookie = AdminTestSession.login(sessions, admin).cookie
    }

    private fun addJson(brandId: Long = brand.id!!, longitude: Double = 127.0276, latitude: Double = 37.4979): String =
        """{"brandId":$brandId,"branchName":"강남역점","address":"서울 강남구 강남대로 396",
            "phone":"02-123-4567","longitude":$longitude,"latitude":$latitude}"""

    private fun addBooth(): ManualPhotoBooth {
        mockMvc.perform(
            post("/admin/photo-booth/manual").cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON).content(addJson()),
        ).andExpect(status().isCreated)
        return manualRepository.findAll().single()
    }

    @Test
    @DisplayName("등록하면 좌표와 함께 저장되고 목록에서 경도·위도로 조회된다")
    fun addAndList() {
        val saved: ManualPhotoBooth = addBooth()
        saved.brandId shouldBe brand.id
        saved.longitude shouldBe 127.0276
        saved.latitude shouldBe 37.4979

        mockMvc.perform(get("/admin/photo-booth/manual").cookie(adminCookie).param("brandId", brand.id.toString()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.totalCount").value(1))
            .andExpect(jsonPath("$.data.manualPhotoBooths[0].id").value(saved.id!!))
            .andExpect(jsonPath("$.data.manualPhotoBooths[0].branchName").value("강남역점"))
            .andExpect(jsonPath("$.data.manualPhotoBooths[0].phone").value("02-123-4567"))
            .andExpect(jsonPath("$.data.manualPhotoBooths[0].longitude").value(127.0276))
            .andExpect(jsonPath("$.data.manualPhotoBooths[0].latitude").value(37.4979))
        mockMvc.perform(get("/admin/photo-booth/manual").cookie(adminCookie).param("brandId", "99999"))
            .andExpect(jsonPath("$.data.totalCount").value(0))
    }

    @Test
    @DisplayName("없거나 삭제된 브랜드로는 등록할 수 없다")
    fun addWithMissingOrDeletedBrandReturnsNotFound() {
        mockMvc.perform(
            post("/admin/photo-booth/manual").cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON).content(addJson(brandId = 99999L)),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))

        brand.softDelete()
        brandRepository.save(brand)
        mockMvc.perform(
            post("/admin/photo-booth/manual").cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON).content(addJson()),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
        manualRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("좌표가 한국 범위를 벗어나거나 필수값이 없으면 400 이다")
    fun addWithInvalidInputReturns400() {
        // 경도·위도 뒤바꿈, 자릿수 오타, 0·0 은 모두 한국 범위에서 걸린다
        listOf(37.4979 to 127.0276, 12.70276 to 37.4979, 0.0 to 0.0).forEach { (longitude, latitude) ->
            mockMvc.perform(
                post("/admin/photo-booth/manual").cookie(adminCookie)
                    .contentType(
                        MediaType.APPLICATION_JSON,
                    ).content(addJson(longitude = longitude, latitude = latitude)),
            ).andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        }
        mockMvc.perform(
            post("/admin/photo-booth/manual").cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"brandId":${brand.id},"branchName":" ","address":"서울","longitude":127.0,"latitude":37.0}""",
                ),
        ).andExpect(status().isBadRequest)
        manualRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("부분 수정은 넘긴 필드만 바꾸고, 경도·위도는 함께 넘기며 한국 범위여야 한다")
    fun partialUpdate() {
        val saved: ManualPhotoBooth = addBooth()

        mockMvc.perform(
            patch("/admin/photo-booth/manual/{id}", saved.id!!).cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"branchName":"강남역 2호점","longitude":127.1,"latitude":37.5}"""),
        ).andExpect(status().isOk)
        val updated: ManualPhotoBooth = manualRepository.findById(saved.id!!).get()
        updated.branchName shouldBe "강남역 2호점"
        updated.address shouldBe "서울 강남구 강남대로 396"
        updated.longitude shouldBe 127.1
        updated.latitude shouldBe 37.5

        // phone 은 빈 문자열로 지우고, 브랜드는 바꿀 수 없어 보내도 무시된다
        mockMvc.perform(
            patch("/admin/photo-booth/manual/{id}", saved.id!!).cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON).content("""{"phone":"","brandId":99999}"""),
        ).andExpect(status().isOk)
        manualRepository.findById(saved.id!!).get().phone shouldBe null
        manualRepository.findById(saved.id!!).get().brandId shouldBe brand.id

        mockMvc.perform(
            patch("/admin/photo-booth/manual/{id}", saved.id!!).cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON).content("""{"longitude":12.7,"latitude":37.5}"""),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        mockMvc.perform(
            patch("/admin/photo-booth/manual/{id}", saved.id!!).cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON).content("""{"longitude":128.0}"""),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        mockMvc.perform(
            patch("/admin/photo-booth/manual/{id}", saved.id!!).cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON).content("{}"),
        ).andExpect(status().isBadRequest)
        mockMvc.perform(
            patch("/admin/photo-booth/manual/{id}", 99999L).cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON).content("""{"branchName":"없는 지점"}"""),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
    }

    @Test
    @DisplayName("삭제하면 행은 남고 목록에서 빠지며, 다시 삭제하면 NOT_FOUND 다")
    fun softDelete() {
        val saved: ManualPhotoBooth = addBooth()

        mockMvc.perform(delete("/admin/photo-booth/manual/{id}", saved.id!!).cookie(adminCookie))
            .andExpect(status().isOk)

        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM TB_PHOTO_BOOTH_MANUAL WHERE id = ? AND deleted_at IS NOT NULL",
            Long::class.java,
            saved.id,
        ) shouldBe 1L
        mockMvc.perform(get("/admin/photo-booth/manual").cookie(adminCookie))
            .andExpect(jsonPath("$.data.totalCount").value(0))
        mockMvc.perform(delete("/admin/photo-booth/manual/{id}", saved.id!!).cookie(adminCookie))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
    }

    @Test
    @DisplayName("비로그인은 401, ADMIN 이 아닌 사용자는 403 이다")
    fun requiresAdmin() {
        mockMvc.perform(get("/admin/photo-booth/manual")).andExpect(status().isUnauthorized)

        val userCookie: Cookie = AdminTestSession.login(sessions, AdminTestSession.createUser(userRepository)).cookie
        mockMvc.perform(get("/admin/photo-booth/manual").cookie(userCookie)).andExpect(status().isForbidden)
        mockMvc.perform(
            post("/admin/photo-booth/manual").cookie(userCookie)
                .contentType(MediaType.APPLICATION_JSON).content(addJson()),
        ).andExpect(status().isForbidden)
        manualRepository.count() shouldBe 0L
    }
}
