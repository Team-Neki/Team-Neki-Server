package com.neki.admin.brand

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.admin.auth.AdminTestSession
import com.neki.core.code.ResultCode
import com.neki.domain.brand.infra.persist.jpa.JpaBrandRepository
import com.neki.domain.brand.models.Brand
import com.neki.domain.media.infra.persist.jpa.JpaMediaRepository
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.user.infra.persist.jpa.JpaUserRepository
import com.neki.domain.user.models.RoleType
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.Cookie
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import com.neki.domain.media.models.MediaType as DomainMediaType

/**
 * fileName       : BrandAdminMediaFlowTest
 * description    : 브랜드 이미지(storageKey) 등록·수정·삭제 flow와 예외 처리 통합 테스트
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BrandAdminMediaFlowTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var objectMapper: ObjectMapper

    @Autowired
    lateinit var brandRepository: JpaBrandRepository

    @Autowired
    lateinit var mediaRepository: JpaMediaRepository

    @Autowired
    lateinit var userRepository: JpaUserRepository

    @Autowired
    lateinit var sessions: JdbcIndexedSessionRepository

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    private lateinit var adminCookie: Cookie
    private lateinit var uploaderCookie: Cookie
    private var uploaderId: Long = 0

    @BeforeEach
    fun setUp() {
        jdbcTemplate.update("DELETE FROM TB_PHOTO_BOOTH_MANUAL")
        jdbcTemplate.update("DELETE FROM tb_photo_booth_search_read")
        jdbcTemplate.update("DELETE FROM tb_photo_booth_search_write")
        brandRepository.deleteAll()
        mediaRepository.deleteAll()
        val uploader = AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)
        uploaderId = uploader.id!!
        uploaderCookie = AdminTestSession.login(sessions, uploader).cookie
        val actingAdmin = AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)
        adminCookie = AdminTestSession.login(sessions, actingAdmin).cookie
    }

    private fun seedMedia(type: DomainMediaType = DomainMediaType.LOGO): Media = mediaRepository.save(
        Media(
            storageKey = "logo/test-${System.nanoTime()}.png",
            ownerId = uploaderId,
            mediaType = type,
            contentType = "image/png",
            adminManaged = true,
        ),
    )

    private fun adminPost(path: String) = post(path).cookie(adminCookie)

    private fun adminPatch(path: String, vararg uriVariables: Any) = patch(path, *uriVariables).cookie(adminCookie)

    private fun adminDelete(path: String, vararg uriVariables: Any) = delete(path, *uriVariables).cookie(adminCookie)

    private fun issueMediaAsUploader(): Media {
        val response = mockMvc.perform(
            post("/admin/media/upload").cookie(uploaderCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"items":[{"mediaType":"LOGO","contentType":"image/webp"}]}"""),
        ).andExpect(status().isOk).andReturn().response
        val storageKey = objectMapper.readTree(response.contentAsString)["data"]["items"][0]["storageKey"].asText()
        return mediaRepository.findAllByStorageKeyIn(listOf(storageKey)).single()
    }

    private fun seedBrand(): Brand = brandRepository.save(
        Brand.of("포토그레이", "PHOTOGRAY", SEED_MEDIA_ID, supportAndroidQr = true, supportIosQr = true),
    )

    @Test
    @DisplayName("등록 시 storageKey 의 미디어와 exposeToMap이 함께 저장된다")
    fun addBrandStoresMediaId() {
        val media: Media = issueMediaAsUploader()
        mockMvc.perform(
            adminPost("/admin/brand")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"name":"포토그레이","code":"PHOTOGRAY","storageKey":"${media.storageKey}",
                        "supportAndroidQr":true,"supportIosQr":true,"exposeToMap":true}""",
                ),
        ).andExpect(status().isCreated)

        val saved: Brand? = brandRepository.findByCode("PHOTOGRAY")
        saved!!.mediaId shouldBe media.id
        saved.exposeToMap shouldBe true
        mediaRepository.findById(media.id!!).get().ownerId shouldBe uploaderId
        mediaRepository.findById(media.id!!).get().status shouldBe MediaStatus.UPLOADED

        mockMvc.perform(get("/admin/brand").cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.brandInfos[0].id").value(saved.id))
            .andExpect(jsonPath("$.data.brandInfos[0].code").value("PHOTOGRAY"))
            .andExpect(jsonPath("$.data.brandInfos[0].mediaId").doesNotExist())
            .andExpect(jsonPath("$.data.brandInfos[0].storageKey").value(media.storageKey))
    }

    @Test
    @DisplayName("목록과 검색은 업로드가 확인된 로고만 storageKey 를 내려주고, 로고가 없거나 확인 전이면 null 이다")
    fun brandListAndSearchReturnStorageKeyOnlyForUploadedLogo() {
        val uploaded: Media = seedMedia().also { it.markAsUploaded() }.let { mediaRepository.save(it) }
        val pending: Media = seedMedia()
        brandRepository.save(Brand.of("포토C", "PHOTO_C", uploaded.id!!, supportAndroidQr = true, supportIosQr = true))
        brandRepository.save(Brand.of("포토B", "PHOTO_B", pending.id!!, supportAndroidQr = true, supportIosQr = true))
        brandRepository.save(Brand(name = "포토A", code = "PHOTO_A", mediaId = null))

        // 이름 내림차순이라 C, B, A 순서다
        listOf(get("/admin/brand"), get("/admin/brand/search").param("keyword", "포토")).forEach { request ->
            mockMvc.perform(request.cookie(adminCookie))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.brandInfos[0].storageKey").value(uploaded.storageKey))
                .andExpect(jsonPath("$.data.brandInfos[1].storageKey").value(nullValue()))
                .andExpect(jsonPath("$.data.brandInfos[2].storageKey").value(nullValue()))
        }
    }

    @Test
    @DisplayName("storageKey 만 넘겨 수정하면 이미지만 교체된다")
    fun updateOnlyMediaId() {
        val brand: Brand = seedBrand()
        val media: Media = seedMedia()

        mockMvc.perform(
            adminPatch("/admin/brand/{brandId}", brand.id!!)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"storageKey":"${media.storageKey}"}"""),
        ).andExpect(status().isOk)

        val updated: Brand = brandRepository.findById(brand.id!!).get()
        updated.mediaId shouldBe media.id
        updated.name shouldBe "포토그레이"
        mediaRepository.findById(media.id!!).get().status shouldBe MediaStatus.UPLOADED
    }

    @Test
    @DisplayName("관리자 업로드 표시가 없는 기존 로고를 그대로 보내도 다른 필드를 수정할 수 있다")
    fun updateWithUnchangedLegacyMediaId() {
        val legacy: Media = mediaRepository.save(
            Media(
                storageKey = "logo/legacy-${System.nanoTime()}.png",
                ownerId = uploaderId,
                mediaType = DomainMediaType.LOGO,
                contentType = "image/png",
            ),
        )
        val brand: Brand = brandRepository.save(
            Brand.of("포토그레이", "PHOTOGRAY", legacy.id!!, supportAndroidQr = true, supportIosQr = true),
        )

        mockMvc.perform(
            adminPatch("/admin/brand/{brandId}", brand.id!!)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"포토그레이","storageKey":"${legacy.storageKey}","exposeToMap":false}"""),
        ).andExpect(status().isOk)

        val updated: Brand = brandRepository.findById(brand.id!!).get()
        updated.mediaId shouldBe legacy.id
        updated.exposeToMap shouldBe false
    }

    @Test
    fun wrongMediaTypeDoesNotCreateBrand() {
        val media: Media = seedMedia(DomainMediaType.POSE)

        mockMvc.perform(
            adminPost("/admin/brand")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"name":"포토그레이","code":"PHOTOGRAY","storageKey":"${media.storageKey}",
                    "supportAndroidQr":true,"supportIosQr":true,"exposeToMap":true}""",
                ),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))

        brandRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("없는 storageKey 로 등록하면 UPLOAD_FAILED 이고 브랜드가 생기지 않는다")
    fun unknownStorageKeyDoesNotCreateBrand() {
        mockMvc.perform(
            adminPost("/admin/brand")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"name":"포토그레이","code":"PHOTOGRAY","storageKey":"logo/missing.png",
                    "supportAndroidQr":true,"supportIosQr":true,"exposeToMap":true}""",
                ),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))

        brandRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("일반 사용자 업로드 미디어는 관리자가 브랜드에 연결할 수 없다")
    fun userMediaCannotBecomeAdminBrand() {
        val user = AdminTestSession.createUser(userRepository)
        val ordinary = mediaRepository.save(
            Media(
                storageKey = "logo/ordinary-${System.nanoTime()}.png",
                ownerId = user.id!!,
                mediaType = DomainMediaType.LOGO,
                contentType = "image/png",
            ),
        )

        mockMvc.perform(
            adminPost("/admin/brand")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"name":"포토그레이","code":"PHOTOGRAY","storageKey":"${ordinary.storageKey}",
                        "supportAndroidQr":true,"supportIosQr":true,"exposeToMap":true}""",
                ),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))
        brandRepository.count() shouldBe 0L
        mediaRepository.findById(ordinary.id!!).get().status shouldBe MediaStatus.INITIATED
    }

    @Test
    @DisplayName("storageKey 없이 수정하면 기존 이미지가 유지된다")
    fun updateWithoutMediaIdKeepsImage() {
        val brand: Brand = seedBrand()

        mockMvc.perform(
            adminPatch("/admin/brand/{brandId}", brand.id!!)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"포토이즘"}"""),
        ).andExpect(status().isOk)

        val updated: Brand = brandRepository.findById(brand.id!!).get()
        updated.mediaId shouldBe SEED_MEDIA_ID
        updated.name shouldBe "포토이즘"
    }

    @Test
    @DisplayName("변경할 필드가 하나도 없으면 400 INVALID_PARAMETER")
    fun updateWithNoChangesReturns400() {
        val brand: Brand = seedBrand()

        mockMvc.perform(
            adminPatch("/admin/brand/{brandId}", brand.id!!)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
    }

    @Test
    fun blankBrandFieldsAndCodeOnlyUpdateReturn400() {
        val brand = seedBrand()
        mockMvc.perform(
            adminPost("/admin/brand").contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"name":"  ","code":" ","storageKey":"logo/a.png","supportAndroidQr":true,"supportIosQr":true,"exposeToMap":true}""",
                ),
        ).andExpect(status().isBadRequest)
        mockMvc.perform(
            adminPatch("/admin/brand/{brandId}", brand.id!!).contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"  "}"""),
        ).andExpect(status().isBadRequest)
        // code 는 받지 않는 필드라 code 만 보내면 변경할 필드가 없는 요청이다
        mockMvc.perform(
            adminPatch("/admin/brand/{brandId}", brand.id!!).contentType(MediaType.APPLICATION_JSON)
                .content("""{"code":"NEW_CODE"}"""),
        ).andExpect(status().isBadRequest)
        brandRepository.findById(brand.id!!).get().code shouldBe "PHOTOGRAY"
    }

    @Test
    @DisplayName("수정 요청에 섞인 code 는 무시하고 나머지 필드만 바꾼다")
    fun codeInUpdateRequestIsIgnored() {
        val brand = seedBrand()

        mockMvc.perform(
            adminPatch("/admin/brand/{brandId}", brand.id!!).contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"포토그레이2","code":"NEW_CODE"}"""),
        ).andExpect(status().isOk)

        val updated: Brand = brandRepository.findById(brand.id!!).get()
        updated.name shouldBe "포토그레이2"
        updated.code shouldBe "PHOTOGRAY"
    }

    @Test
    fun referencedBrandCannotBeDeleted() {
        val brand = seedBrand()
        jdbcTemplate.update("$INSERT_MANUAL_BOOTH, NULL)", 999L, brand.id)

        mockMvc.perform(adminDelete("/admin/brand/{brandId}", brand.id!!))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.BRAND_IN_USE.code))
        brandRepository.findById(brand.id!!).get().deletedAt shouldBe null
    }

    @Test
    @DisplayName("삭제된 수동 지점만 남은 브랜드는 삭제할 수 있다")
    fun brandWithOnlyDeletedManualBoothCanBeDeleted() {
        val brand = seedBrand()
        jdbcTemplate.update("$INSERT_MANUAL_BOOTH, CURRENT_TIMESTAMP)", 998L, brand.id)

        mockMvc.perform(adminDelete("/admin/brand/{brandId}", brand.id!!))
            .andExpect(status().isOk)
    }

    @Test
    fun searchIndexOnlyBrandCannotBeDeleted() {
        val brand = seedBrand()
        jdbcTemplate.update(
            """INSERT INTO tb_photo_booth_search_read
                (id, platform, idx, brand_id, brand_name, brand_code, branch_name, location,
                 normalized_brand_name, normalized_branch_name, search_text, region_ids,
                 site_key, source_dt, business_date, indexed_at)
                VALUES (1, ?, 'search-only', ?, ?, ?, '강남점', CAST('SRID=4326;POINT (127 37)' AS GEOMETRY),
                        '포토그레이', '강남점', '포토그레이 강남점', ARRAY[],
                        'test-search-only', CURRENT_DATE, CURRENT_DATE, CURRENT_TIMESTAMP)""",
            brand.code,
            brand.id,
            brand.name,
            brand.code,
        )

        mockMvc.perform(adminDelete("/admin/brand/{brandId}", brand.id!!))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.BRAND_IN_USE.code))
        brandRepository.findById(brand.id!!).get().deletedAt shouldBe null
    }

    @Test
    @DisplayName("존재하지 않는 브랜드를 수정하면 400 NOT_FOUND")
    fun updateMissingBrandReturnsNotFound() {
        mockMvc.perform(
            adminPatch("/admin/brand/{brandId}", 99999L)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"storageKey":"logo/missing.png"}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
    }

    @Test
    @DisplayName("삭제는 soft delete이고 media 연결은 그대로 남는다")
    fun deleteBrandIsSoftDelete() {
        val brand: Brand = seedBrand()

        mockMvc.perform(adminDelete("/admin/brand/{brandId}", brand.id!!))
            .andExpect(status().isOk)

        // soft delete된 행은 @SQLRestriction 때문에 JPA로는 보이지 않으므로 native SQL로 확인한다
        val row: Map<String, Any?> =
            jdbcTemplate.queryForMap("SELECT deleted_at, media_id FROM TB_BRAND WHERE id = ?", brand.id)
        row["deleted_at"].shouldNotBeNull()
        row["media_id"] shouldBe SEED_MEDIA_ID
    }

    companion object {
        // seedMedia 가 만드는 미디어 ID(1부터)와 겹치지 않아야 로고 교체로 판정된다
        private const val SEED_MEDIA_ID = 0L

        // deleted_at 을 마지막 값으로 이어 붙여 쓴다
        private const val INSERT_MANUAL_BOOTH =
            "INSERT INTO TB_PHOTO_BOOTH_MANUAL " +
                "(id, brand_id, branch_name, address, location, created_at, updated_at, deleted_at) " +
                "VALUES (?, ?, '강남점', '서울 강남구', CAST('SRID=4326;POINT (127 37)' AS GEOMETRY), " +
                "CURRENT_TIMESTAMP, CURRENT_TIMESTAMP"
    }
}
