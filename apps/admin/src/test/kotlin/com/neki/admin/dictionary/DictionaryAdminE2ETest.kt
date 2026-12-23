package com.neki.admin.dictionary

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.admin.auth.AdminTestSession
import com.neki.core.code.ResultCode
import com.neki.domain.dictionary.repository.DictionaryRepository
import com.neki.domain.user.infra.persist.jpa.JpaUserRepository
import com.neki.domain.user.models.RoleType
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.Cookie
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.notNullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doAnswer
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.session.jdbc.JdbcIndexedSessionRepository
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/**
 * description    : 검색 사전 카테고리·키워드 관리 E2E 테스트
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DictionaryAdminE2ETest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var objectMapper: ObjectMapper

    @Autowired
    lateinit var userRepository: JpaUserRepository

    @Autowired
    lateinit var sessions: JdbcIndexedSessionRepository

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    // 다른 요청이 먼저 커밋한 상황을 키워드를 읽은 직후 버전을 올려 흉내 낸다
    @MockitoSpyBean
    lateinit var dictionaryRepository: DictionaryRepository

    private lateinit var adminCookie: Cookie

    @BeforeEach
    fun setUp() {
        jdbcTemplate.update("DELETE FROM TB_DICTIONARY_TERM")
        jdbcTemplate.update("DELETE FROM TB_DICTIONARY_CATEGORY")
        adminCookie =
            AdminTestSession.login(sessions, AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)).cookie
    }

    private fun postCategory(name: String): ResultActions = mockMvc.perform(
        post("/admin/dictionary/categories").cookie(adminCookie)
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mapOf("name" to name))),
    )

    private fun addCategory(name: String): Long =
        dataOf(postCategory(name).andExpect(status().isCreated))["id"].asLong()

    private fun keywordJson(
        keyword: String?,
        synonyms: List<String?> = emptyList(),
        typos: List<String?> = emptyList(),
        abbreviations: List<String?> = emptyList(),
    ): String = objectMapper.writeValueAsString(
        mapOf("keyword" to keyword, "synonyms" to synonyms, "typos" to typos, "abbreviations" to abbreviations),
    )

    private fun postKeyword(categoryId: Long, body: String): ResultActions = mockMvc.perform(
        post("/admin/dictionary/categories/{categoryId}/keywords", categoryId).cookie(adminCookie)
            .contentType(MediaType.APPLICATION_JSON).content(body),
    )

    private fun addKeyword(categoryId: Long, body: String): Long =
        dataOf(postKeyword(categoryId, body).andExpect(status().isCreated))["id"].asLong()

    private fun putKeyword(keywordId: Long, body: String): ResultActions = mockMvc.perform(
        put("/admin/dictionary/keywords/{keywordId}", keywordId).cookie(adminCookie)
            .contentType(MediaType.APPLICATION_JSON).content(body),
    )

    private fun getKeywords(categoryId: Long, vararg params: Pair<String, String>): ResultActions = mockMvc.perform(
        get("/admin/dictionary/categories/{categoryId}/keywords", categoryId).cookie(adminCookie).apply {
            params.forEach { (name, value) -> param(name, value) }
        },
    )

    private fun dataOf(result: ResultActions) =
        objectMapper.readTree(result.andReturn().response.getContentAsString(Charsets.UTF_8))["data"]

    private fun termCount(): Long =
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM TB_DICTIONARY_TERM", Long::class.java)!!

    @Test
    @DisplayName("카테고리는 이름 앞뒤 공백만 지워 추가·변경하고, 같은 이름은 409 D-22, 키워드가 있으면 삭제가 400 D-23 이다")
    fun categoryCrud() {
        postCategory("브랜드").andExpect(status().isCreated)
            .andExpect(jsonPath("$.data.name").value("브랜드"))
            .andExpect(jsonPath("$.data.keywordCount").value(0))
        val subwayId: Long = dataOf(
            postCategory("  지하철  ").andExpect(jsonPath("$.data.name").value("지하철")),
        )["id"].asLong()
        val brandId: Long = jdbcTemplate.queryForObject(
            "SELECT id FROM TB_DICTIONARY_CATEGORY WHERE name = '브랜드'",
            Long::class.java,
        )!!

        postCategory(" 브랜드").andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_DICTIONARY_CATEGORY_NAME.code))
        listOf(" ", "가".repeat(51)).forEach {
            postCategory(it).andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        }

        addKeyword(brandId, keywordJson("인생네컷"))
        mockMvc.perform(get("/admin/dictionary/categories").cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data[*].name", contains("브랜드", "지하철")))
            .andExpect(jsonPath("$.data[0].keywordCount").value(1))
            .andExpect(jsonPath("$.data[1].keywordCount").value(0))

        val rename = { id: Long, name: String ->
            mockMvc.perform(
                patch("/admin/dictionary/categories/{categoryId}", id).cookie(adminCookie)
                    .contentType(MediaType.APPLICATION_JSON).content(
                        objectMapper.writeValueAsString(
                            mapOf(
                                "name" to name,
                            ),
                        ),
                    ),
            )
        }
        rename(subwayId, "지하철역 ").andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(subwayId))
            .andExpect(jsonPath("$.data.name").value("지하철역"))
        rename(brandId, "브랜드").andExpect(status().isOk).andExpect(jsonPath("$.data.keywordCount").value(1))
        rename(subwayId, "브랜드").andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_DICTIONARY_CATEGORY_NAME.code))
        rename(99999L, "없음").andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))

        mockMvc.perform(delete("/admin/dictionary/categories/{categoryId}", brandId).cookie(adminCookie))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.DICTIONARY_CATEGORY_NOT_EMPTY.code))
        mockMvc.perform(delete("/admin/dictionary/categories/{categoryId}", subwayId).cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data").doesNotExist())
        mockMvc.perform(delete("/admin/dictionary/categories/{categoryId}", subwayId).cookie(adminCookie))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
    }

    @Test
    @DisplayName("키워드를 변형어와 함께 추가하고, 수정은 자기 용어를 자리만 바꿔도 되며, 삭제하면 변형어도 지워진다")
    fun keywordCreateUpdateDelete() {
        val categoryId: Long = addCategory("브랜드")

        val created = dataOf(
            postKeyword(
                categoryId,
                keywordJson("인생네컷", listOf("Life4Cuts"), listOf("인셍네컷", "인생넷컷"), listOf("인네컷")),
            ).andExpect(status().isCreated)
                .andExpect(jsonPath("$.data.keyword").value("인생네컷"))
                .andExpect(jsonPath("$.data.synonyms", contains("Life4Cuts")))
                .andExpect(jsonPath("$.data.typos", contains("인셍네컷", "인생넷컷")))
                .andExpect(jsonPath("$.data.abbreviations", contains("인네컷")))
                .andExpect(jsonPath("$.data.updatedAt", notNullValue())),
        )
        val keywordId: Long = created["id"].asLong()
        termCount() shouldBe 5L

        putKeyword(keywordId, keywordJson(" 인네컷 ", typos = listOf("인셍네컷"), abbreviations = listOf("인생네컷")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(keywordId))
            .andExpect(jsonPath("$.data.keyword").value("인네컷"))
            .andExpect(jsonPath("$.data.synonyms", empty<Any>()))
            .andExpect(jsonPath("$.data.typos", contains("인셍네컷")))
            .andExpect(jsonPath("$.data.abbreviations", contains("인생네컷")))
        termCount() shouldBe 3L

        val variantId: Long = jdbcTemplate.queryForObject(
            "SELECT id FROM TB_DICTIONARY_TERM WHERE term = '인셍네컷'",
            Long::class.java,
        )!!
        putKeyword(variantId, keywordJson("변형어")).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
        postKeyword(99999L, keywordJson("없는 카테고리")).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))

        mockMvc.perform(delete("/admin/dictionary/keywords/{keywordId}", keywordId).cookie(adminCookie))
            .andExpect(status().isOk)
        termCount() shouldBe 0L
        mockMvc.perform(delete("/admin/dictionary/keywords/{keywordId}", keywordId).cookie(adminCookie))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
    }

    @Test
    @DisplayName("키워드를 읽은 뒤 다른 요청이 먼저 고쳤으면 수정·삭제는 409 D-25 이고 변형어는 그대로다")
    fun staleKeywordIsConflict() {
        val categoryId: Long = addCategory("브랜드")
        val keywordId: Long = addKeyword(categoryId, keywordJson("포토이즘", synonyms = listOf("photoism")))
        // 같은 트랜잭션의 연결로 올리므로 이어지는 UPDATE·DELETE 의 version 조건이 0 행이 된다
        doAnswer { invocation ->
            invocation.callRealMethod().also {
                jdbcTemplate.update("UPDATE TB_DICTIONARY_TERM SET version = version + 1 WHERE id = ?", keywordId)
            }
        }.`when`(dictionaryRepository).findKeyword(keywordId)

        putKeyword(keywordId, keywordJson("포토이즘", synonyms = listOf("포이"))).andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_DICTIONARY_KEYWORD_MODIFIED.code))
        mockMvc.perform(delete("/admin/dictionary/keywords/{keywordId}", keywordId).cookie(adminCookie))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_DICTIONARY_KEYWORD_MODIFIED.code))
        getKeywords(categoryId).andExpect(jsonPath("$.data.keywords[0].synonyms", contains("photoism")))
    }

    @Test
    @DisplayName("카테고리 안에서는 앞뒤 공백을 지운 글자 그대로 겹치면 409 D-21 이고, 대소문자가 다르면 다른 글자다")
    fun exactTextUniqueness() {
        val categoryId: Long = addCategory("브랜드")
        val photoId: Long = addKeyword(categoryId, keywordJson("Photo", typos = listOf("Foto")))

        postKeyword(categoryId, keywordJson("photo")).andExpect(status().isCreated)
        postKeyword(categoryId, keywordJson("  Photo  ")).andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_DICTIONARY_TERM.code))
        postKeyword(categoryId, keywordJson("Pic", synonyms = listOf("Foto"))).andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_DICTIONARY_TERM.code))
        // 충돌한 요청은 키워드 행도 남기지 않는다
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM TB_DICTIONARY_TERM WHERE term = 'Pic'",
            Long::class.java,
        ) shouldBe
            0L

        putKeyword(photoId, keywordJson("Photo", abbreviations = listOf("photo"))).andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_DICTIONARY_TERM.code))
        // 수정 충돌도 롤백되어 기존 변형어가 그대로다
        getKeywords(categoryId, "query" to "Foto").andExpect(jsonPath("$.data.keywords[0].typos", contains("Foto")))
        termCount() shouldBe 3L
    }

    @Test
    @DisplayName("요청 안 중복·빈 글자·길이·개수를 어기면 400 D-01 이고 아무것도 저장하지 않는다")
    fun invalidKeywordRequests() {
        val categoryId: Long = addCategory("브랜드")
        listOf(
            keywordJson("A", synonyms = listOf("A")),
            keywordJson("A", typos = listOf("B"), abbreviations = listOf(" B ")),
            keywordJson("A", synonyms = listOf(" ")),
            keywordJson("A", synonyms = listOf("B", null)),
            keywordJson(""),
            keywordJson("가".repeat(101)),
            keywordJson("A", synonyms = (1..51).map { "s$it" }),
            """{"synonyms":[]}""",
        ).forEach {
            postKeyword(categoryId, it).andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        }
        termCount() shouldBe 0L

        // 길이는 앞뒤 공백을 지운 뒤 잰다
        postKeyword(categoryId, keywordJson("  " + "가".repeat(100) + "  ", synonyms = (1..50).map { "s$it" }))
            .andExpect(status().isCreated)
    }

    @Test
    @DisplayName("다른 카테고리에는 같은 글자를 쓸 수 있다")
    fun sameTextAcrossCategories() {
        val brandId: Long = addCategory("브랜드")
        val branchId: Long = addCategory("지점명")

        postKeyword(brandId, keywordJson("홍대", synonyms = listOf("홍익대"))).andExpect(status().isCreated)
        postKeyword(branchId, keywordJson("홍익대", synonyms = listOf("홍대"))).andExpect(status().isCreated)
    }

    @Test
    @DisplayName("키워드 목록은 키워드 오름차순으로 페이지를 나누고, query 는 키워드나 변형어를 대소문자 무시로 찾는다")
    fun listQueryAndPagination() {
        val categoryId: Long = addCategory("브랜드")
        addKeyword(categoryId, keywordJson("다이소", synonyms = listOf("Daiso")))
        addKeyword(categoryId, keywordJson("나무", abbreviations = listOf("NM")))
        addKeyword(categoryId, keywordJson("가나다", typos = listOf("가나라", "a_b%")))

        getKeywords(categoryId, "size" to "2").andExpect(status().isOk)
            .andExpect(jsonPath("$.data.totalCount").value(3))
            .andExpect(jsonPath("$.data.totalPages").value(2))
            .andExpect(jsonPath("$.data.keywords[*].keyword", contains("가나다", "나무")))
            .andExpect(jsonPath("$.data.keywords[0].typos", contains("가나라", "a_b%")))
        getKeywords(categoryId, "size" to "2", "page" to "1")
            .andExpect(jsonPath("$.data.keywords[*].keyword", contains("다이소")))

        getKeywords(categoryId, "query" to "daiso").andExpect(jsonPath("$.data.keywords[*].keyword", contains("다이소")))
        getKeywords(categoryId, "query" to " 나 ")
            .andExpect(jsonPath("$.data.totalCount").value(2))
            .andExpect(jsonPath("$.data.keywords[*].keyword", contains("가나다", "나무")))
        getKeywords(categoryId, "query" to "nm").andExpect(jsonPath("$.data.keywords[*].keyword", contains("나무")))
        // LIKE 특수문자는 글자 그대로 찾는다
        getKeywords(categoryId, "query" to "%").andExpect(jsonPath("$.data.keywords[*].keyword", contains("가나다")))
        getKeywords(categoryId, "query" to "   ").andExpect(jsonPath("$.data.totalCount").value(3))

        getKeywords(categoryId, "size" to "101").andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        getKeywords(99999L).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
    }

    private fun bulkRow(
        category: String,
        keyword: String,
        synonyms: List<String?> = emptyList(),
        typos: List<String?> = emptyList(),
        abbreviations: List<String?> = emptyList(),
    ) = mapOf(
        "category" to category,
        "keyword" to keyword,
        "synonyms" to synonyms,
        "typos" to typos,
        "abbreviations" to abbreviations,
    )

    private fun postBulk(vararg rows: Map<String, Any?>): ResultActions = mockMvc.perform(
        post("/admin/dictionary/keywords/bulk").cookie(adminCookie)
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mapOf("rows" to rows))),
    )

    @Test
    @DisplayName("일괄 등록은 카테고리 이름으로 키워드를 넣고, 같은 키워드가 있으면 세 목록을 통째로 바꾼다")
    fun bulkCreatesAndReplaces() {
        val brandId: Long = addCategory("브랜드")
        val subwayId: Long = addCategory("지하철")
        addKeyword(brandId, keywordJson("포토이즘", synonyms = listOf("포토 이즘"), typos = listOf("포토이줌")))

        postBulk(
            bulkRow(" 지하철 ", "강남역", synonyms = listOf("강남")),
            bulkRow("브랜드", " 포토이즘 ", synonyms = listOf("포토 이즘", "photoism"), abbreviations = listOf("포이")),
            bulkRow("브랜드", "인생네컷", typos = listOf("인생네컨")),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.created").value(2))
            .andExpect(jsonPath("$.data.updated").value(1))
            .andExpect(jsonPath("$.data.errors", empty<Any>()))

        getKeywords(brandId)
            .andExpect(jsonPath("$.data.keywords[*].keyword", contains("인생네컷", "포토이즘")))
            .andExpect(jsonPath("$.data.keywords[1].synonyms", contains("포토 이즘", "photoism")))
            .andExpect(jsonPath("$.data.keywords[1].typos", empty<Any>()))
            .andExpect(jsonPath("$.data.keywords[1].abbreviations", contains("포이")))
            .andExpect(jsonPath("$.data.keywords[0].typos", contains("인생네컨")))
        getKeywords(subwayId).andExpect(jsonPath("$.data.keywords[0].synonyms", contains("강남")))
    }

    @Test
    @DisplayName("일괄 등록에서 한 행이라도 틀리면 아무것도 저장하지 않고 행별 사유를 돌려준다")
    fun bulkRejectsWholeRequestOnRowErrors() {
        val brandId: Long = addCategory("브랜드")
        addKeyword(brandId, keywordJson("포토이즘", synonyms = listOf("포토 이즘")))
        val before: Long = termCount()

        postBulk(
            bulkRow("브랜드", "하루필름"),
            bulkRow("없는카테고리", "강남역"),
            bulkRow("브랜드", "포토그레이", synonyms = listOf("포토 이즘")),
            bulkRow("브랜드", "포토시그니처", synonyms = listOf("하루필름")),
            bulkRow("브랜드", "인생네컷", synonyms = listOf("인생네컷")),
            bulkRow("브랜드", "플랜비", typos = listOf(null)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.created").value(0))
            .andExpect(jsonPath("$.data.updated").value(0))
            .andExpect(jsonPath("$.data.errors[*].row", contains(2, 3, 4, 5, 6)))
            .andExpect(jsonPath("$.data.errors[0].message").value("없는 카테고리입니다: 없는카테고리"))
            .andExpect(jsonPath("$.data.errors[1].message").value("'포토 이즘' 은 키워드 '포토이즘' 에 이미 있습니다"))
            .andExpect(jsonPath("$.data.errors[2].message").value("'하루필름' 이 1행과 겹칩니다"))
        termCount() shouldBe before

        postBulk().andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
    }

    @Test
    @DisplayName("비로그인은 401, ADMIN 이 아닌 사용자는 403 이다")
    fun requiresAdmin() {
        mockMvc.perform(get("/admin/dictionary/categories")).andExpect(status().isUnauthorized)

        val userCookie: Cookie = AdminTestSession.login(sessions, AdminTestSession.createUser(userRepository)).cookie
        mockMvc.perform(get("/admin/dictionary/categories").cookie(userCookie)).andExpect(status().isForbidden)
    }
}
