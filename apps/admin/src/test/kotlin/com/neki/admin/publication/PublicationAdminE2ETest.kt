package com.neki.admin.publication

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.neki.admin.auth.AdminTestSession
import com.neki.core.code.ResultCode
import com.neki.core.exception.BusinessException
import com.neki.domain.publication.infra.persist.jpa.JpaPublicationRepository
import com.neki.domain.publication.infra.persist.jpa.JpaPublicationVersionRepository
import com.neki.domain.publication.models.Publication
import com.neki.domain.publication.models.PublicationFeature
import com.neki.domain.user.infra.persist.jpa.JpaUserRepository
import com.neki.domain.user.models.RoleType
import com.neki.domain.user.models.User
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
import jakarta.servlet.http.Cookie
import org.hamcrest.Matchers.contains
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.security.MessageDigest
import java.util.HexFormat

/**
 * description    : 사전 버전 만들기·발행 요청·설정 E2E 테스트. 업로드·롤백·스케줄 실행은 apps/batch 의 DictionaryPublishJobTest 가 본다
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PublicationAdminE2ETest {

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

    @Autowired
    lateinit var publicationRepository: JpaPublicationRepository

    @Autowired
    lateinit var versionRepository: JpaPublicationVersionRepository

    @Autowired
    lateinit var runner: FakePublicationRunner

    private lateinit var admin: User
    private lateinit var adminCookie: Cookie

    @BeforeEach
    fun setUp() {
        listOf(
            "TB_PUBLICATION_HISTORY",
            "TB_PUBLICATION",
            "TB_PUBLICATION_VERSION",
            "TB_DICTIONARY_TERM",
            "TB_DICTIONARY_CATEGORY",
        ).forEach { jdbcTemplate.update("DELETE FROM $it") }
        // 운영은 V55 가 넣는 행이다. H2 테스트 스키마는 엔티티로 만들어 직접 넣는다
        publicationRepository.save(Publication(PublicationFeature.DICTIONARY, "search/dictionary", false, 60))
        runner.clear()
        admin = AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)
        adminCookie = AdminTestSession.login(sessions, admin).cookie
    }

    private fun json(value: Any): String = objectMapper.writeValueAsString(value)

    private fun dataOf(result: ResultActions): JsonNode =
        objectMapper.readTree(result.andReturn().response.getContentAsString(Charsets.UTF_8))["data"]

    private fun adminPost(path: String, vararg uriVariables: Any) = post(path, *uriVariables).cookie(adminCookie)

    private fun addCategory(name: String): Long = dataOf(
        mockMvc.perform(
            adminPost("/admin/dictionary/categories").contentType(MediaType.APPLICATION_JSON).content(
                json(
                    mapOf(
                        "name" to name,
                    ),
                ),
            ),
        ).andExpect(status().isCreated),
    )["id"].asLong()

    private fun addKeyword(
        categoryId: Long,
        keyword: String,
        synonyms: List<String> = emptyList(),
        typos: List<String> = emptyList(),
    ) {
        mockMvc.perform(
            adminPost("/admin/dictionary/categories/{categoryId}/keywords", categoryId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json(
                        mapOf(
                            "keyword" to keyword,
                            "synonyms" to synonyms,
                            "typos" to typos,
                            "abbreviations" to listOf<String>(),
                        ),
                    ),
                ),
        ).andExpect(status().isCreated)
    }

    private fun createVersion(note: String? = null): ResultActions = mockMvc.perform(
        adminPost("/admin/publications/dictionary/versions").contentType(MediaType.APPLICATION_JSON).content(
            json(
                mapOf(
                    "note" to note,
                ),
            ),
        ),
    )

    private fun publish(version: Int): ResultActions =
        mockMvc.perform(adminPost("/admin/publications/dictionary/versions/{version}/publish", version))

    private fun history(): ResultActions =
        mockMvc.perform(get("/admin/publications/dictionary/history").cookie(adminCookie)).andExpect(status().isOk)

    private fun updateSettings(body: String): ResultActions = mockMvc.perform(
        patch(
            "/admin/publications/dictionary",
        ).cookie(adminCookie).contentType(MediaType.APPLICATION_JSON).content(body),
    )

    private fun sha256(bytes: ByteArray): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    @Test
    @DisplayName("버전 만들기는 사전 전체를 고정된 순서의 JSON 으로 저장하고 버전 번호를 1씩 올린다")
    fun createVersionSnapshotsDictionary() {
        val brandId: Long = addCategory("브랜드")
        val subwayId: Long = addCategory("지하철")
        addKeyword(brandId, "포토이즘", synonyms = listOf("Photoism", "포토 이즘"))
        addKeyword(brandId, "인생네컷", typos = listOf("인셍네컷"))

        createVersion("  첫 버전  ").andExpect(status().isCreated)
            .andExpect(jsonPath("$.data.version").value(1))
            .andExpect(jsonPath("$.data.note").value("첫 버전"))
            .andExpect(jsonPath("$.data.createdBy").value(admin.email))
            .andExpect(jsonPath("$.data.active").value(false))
            .andExpect(jsonPath("$.data.s3Key").value(nullValue()))
        mockMvc.perform(adminPost("/admin/publications/dictionary/versions")).andExpect(status().isCreated)
            .andExpect(jsonPath("$.data.version").value(2))
            .andExpect(jsonPath("$.data.note").value(nullValue()))

        val (first, second) = versionRepository.findAll().sortedBy { it.version }
        first.content shouldStartWith """{"feature":"DICTIONARY","version":1,"createdAt":""""
        val snapshot: JsonNode = objectMapper.readTree(first.content)
        snapshot["createdAt"].asText() shouldEndWith "+09:00"
        snapshot["categories"] shouldBe objectMapper.readTree(
            json(
                listOf(
                    mapOf(
                        "id" to brandId,
                        "name" to "브랜드",
                        "keywords" to listOf(
                            mapOf(
                                "keyword" to "인생네컷",
                                "synonyms" to listOf<String>(),
                                "typos" to listOf("인셍네컷"),
                                "abbreviations" to listOf<String>(),
                            ),
                            mapOf(
                                "keyword" to "포토이즘",
                                "synonyms" to listOf("Photoism", "포토 이즘"),
                                "typos" to listOf<String>(),
                                "abbreviations" to listOf<String>(),
                            ),
                        ),
                    ),
                    mapOf("id" to subwayId, "name" to "지하철", "keywords" to listOf<Any>()),
                ),
            ),
        )
        first.checksum shouldBe sha256(first.content.toByteArray(Charsets.UTF_8))
        first.sizeBytes shouldBe first.content.toByteArray(Charsets.UTF_8).size.toLong()
        // 같은 사전이면 버전 번호와 만든 시각 말고는 같은 본문이다
        val withoutHeader = { content: String ->
            (objectMapper.readTree(content) as ObjectNode).apply { remove(listOf("version", "createdAt")) }
        }
        withoutHeader(second.content) shouldBe withoutHeader(first.content)

        mockMvc.perform(get("/admin/publications/dictionary/versions").cookie(adminCookie).param("size", "1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.totalCount").value(2))
            .andExpect(jsonPath("$.data.totalPages").value(2))
            .andExpect(jsonPath("$.data.versions[*].version", contains(2)))
    }

    @Test
    @DisplayName("발행은 Prefect 에 실행을 요청만 하고 202 로 실행 id 를 돌려주며, 없는 버전은 요청하지 않는다")
    fun publishRequestsRun() {
        createVersion().andExpect(status().isCreated)

        publish(1).andExpect(status().isAccepted)
            .andExpect(jsonPath("$.data.runId").value("run-1"))
        runner.requests shouldBe listOf(FakePublicationRunner.Request(PublicationFeature.DICTIONARY, 1, admin.id))
        // 업로드와 이력은 실행(batch 잡)이 남긴다
        mockMvc.perform(get("/admin/publications/dictionary").cookie(adminCookie))
            .andExpect(jsonPath("$.data.activeVersion").value(nullValue()))
        history().andExpect(jsonPath("$.data.totalCount").value(0))

        publish(99).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
        runner.requests.size shouldBe 1
    }

    @Test
    @DisplayName("Prefect 에 실행을 요청하지 못하면 503 D-24 다")
    fun publishRequestFailure() {
        createVersion().andExpect(status().isCreated)
        runner.failure = BusinessException(ResultCode.PUBLICATION_REQUEST_FAILED)

        publish(1).andExpect(status().isServiceUnavailable)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.PUBLICATION_REQUEST_FAILED.code))
    }

    @Test
    @DisplayName("발행 설정은 prefix 형식과 주기 범위를 지켜야 하고, 모르는 기능은 400 D-01 이다")
    fun settingsValidation() {
        updateSettings("""{"scheduleEnabled":true,"scheduleIntervalMinutes":1}""").andExpect(status().isOk)
            .andExpect(jsonPath("$.data.scheduleEnabled").value(true))
            .andExpect(jsonPath("$.data.scheduleIntervalMinutes").value(1))
            .andExpect(jsonPath("$.data.s3Prefix").value("search/dictionary"))

        listOf(
            """{"s3Prefix":"a//b"}""",
            """{"s3Prefix":"/abs"}""",
            """{"s3Prefix":"사전"}""",
            """{"s3Prefix":" / "}""",
            """{"s3Prefix":"${"a".repeat(201)}"}""",
            """{"scheduleIntervalMinutes":0}""",
            """{"scheduleIntervalMinutes":1441}""",
        ).forEach {
            updateSettings(it).andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        }
        publicationRepository.findById(PublicationFeature.DICTIONARY).get().s3Prefix shouldBe "search/dictionary"

        mockMvc.perform(get("/admin/publications/unknown").cookie(adminCookie)).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        createVersion("가".repeat(256)).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
    }
}
