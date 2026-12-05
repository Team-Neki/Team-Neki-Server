package com.neki.admin.pose

import com.fasterxml.jackson.databind.ObjectMapper
import com.neki.admin.auth.AdminTestSession
import com.neki.core.code.ResultCode
import com.neki.domain.media.external.MediaStorage
import com.neki.domain.media.infra.persist.jpa.JpaMediaRepository
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaStatus
import com.neki.domain.media.models.StoredObject
import com.neki.domain.media.service.MediaService
import com.neki.domain.pose.infra.persist.jpa.JpaPoseRepository
import com.neki.domain.pose.models.HeadCount
import com.neki.domain.pose.models.Pose
import com.neki.domain.pose.models.PoseRelation
import com.neki.domain.pose.service.PoseService
import com.neki.domain.user.infra.persist.jpa.JpaUserRepository
import com.neki.domain.user.models.RoleType
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import jakarta.servlet.http.Cookie
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyList
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.session.jdbc.JdbcIndexedSessionRepository
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import com.neki.domain.media.models.MediaType as DomainMediaType

/**
 * fileName       : PoseAdminMediaFlowTest
 * description    : 포즈 이미지(storageKey) 등록·교체 flow와 예외 처리 통합 테스트
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PoseAdminMediaFlowTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var objectMapper: ObjectMapper

    @Autowired
    lateinit var poseRepository: JpaPoseRepository

    @Autowired
    lateinit var mediaRepository: JpaMediaRepository

    @Autowired
    lateinit var userRepository: JpaUserRepository

    @Autowired
    lateinit var sessions: JdbcIndexedSessionRepository

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    // 테스트용 저장소는 항상 객체가 있다고 답하므로 S3 객체가 없는 경우만 덮어쓴다
    @MockitoSpyBean
    lateinit var mediaStorage: MediaStorage

    // H2 스키마에는 uk_pose_source_key 가 없어 동시 등록의 UNIQUE 위반은 저장 단계에서 흉내 낸다
    @MockitoSpyBean
    lateinit var poseService: PoseService

    private lateinit var adminCookie: Cookie
    private lateinit var uploaderCookie: Cookie
    private var uploaderId: Long = 0

    @BeforeEach
    fun setUp() {
        poseRepository.deleteAll()
        mediaRepository.deleteAll()
        val uploader = AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)
        uploaderId = uploader.id!!
        uploaderCookie = AdminTestSession.login(sessions, uploader).cookie
        val actingAdmin = AdminTestSession.createUser(userRepository, RoleType.ADMIN.role)
        adminCookie = AdminTestSession.login(sessions, actingAdmin).cookie
    }

    private fun seedMedia(type: DomainMediaType = DomainMediaType.POSE): Media = mediaRepository.save(
        Media(
            storageKey = "pose/test-${System.nanoTime()}.png",
            ownerId = uploaderId,
            mediaType = type,
            contentType = "image/png",
            adminManaged = true,
        ),
    )

    private fun adminPost(path: String) = post(path).cookie(adminCookie)

    private fun adminPatch(path: String, vararg uriVariables: Any) = patch(path, *uriVariables).cookie(adminCookie)

    private fun issueMediaAsUploader(): Media {
        val response = mockMvc.perform(
            post("/admin/media/upload").cookie(uploaderCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"items":[{"mediaType":"POSE","contentType":"image/webp"}]}"""),
        ).andExpect(status().isOk).andReturn().response
        val storageKey = objectMapper.readTree(response.contentAsString)["data"]["items"][0]["storageKey"].asText()
        return mediaRepository.findAllByStorageKeyIn(listOf(storageKey)).single()
    }

    private fun seedPose(mediaId: Long = 10L, headCount: HeadCount = HeadCount.ONE): Pose =
        poseRepository.save(Pose(userId = null, mediaId = mediaId, headCount = headCount))

    private fun uploadsJson(vararg storageKeys: String): String = storageKeys.joinToString(
        prefix = """{"uploads":[""",
        postfix = "]}",
    ) { """{"storageKey":"$it","headCount":"ONE"}""" }

    @Test
    @DisplayName("일괄 등록 시 storageKey 의 미디어가 함께 저장된다")
    fun uploadPosesStoresMediaIds() {
        val first: Media = issueMediaAsUploader()
        val second: Media = seedMedia()
        mockMvc.perform(
            adminPost("/admin/pose")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"uploads":[
                        {"storageKey":"${first.storageKey}","headCount":"ONE","memo":null},
                        {"storageKey":"${second.storageKey}","headCount":"TWO","memo":"둘이서"}
                    ]}""",
                ),
        ).andExpect(status().isCreated)

        val saved: List<Pose> = poseRepository.findAll()
        saved.map { it.mediaId } shouldContainExactlyInAnyOrder listOf(first.id!!, second.id!!)
        saved.forEach { it.userId shouldBe null }
        mediaRepository.findById(first.id!!).get().ownerId shouldBe uploaderId
        mediaRepository.findById(first.id!!).get().status shouldBe MediaStatus.UPLOADED
        mediaRepository.findById(second.id!!).get().status shouldBe MediaStatus.UPLOADED
    }

    @Test
    @DisplayName("같은 storageKey 의 비 관리자 행(공유 저장 복사본)이 있어도 관리자 행으로 등록된다")
    fun uploadPosesUsesAdminRowWhenSameKeyHasNonAdminCopy() {
        val admin: Media = seedMedia()
        // H2 에는 V54 partial unique 가 없어 같은 key 의 비 관리자 행을 바로 넣을 수 있다
        val copy: Media = mediaRepository.save(
            Media(
                storageKey = admin.storageKey,
                ownerId = uploaderId + 1000,
                mediaType = DomainMediaType.PHOTO_BOOTH,
                status = MediaStatus.UPLOADED,
                contentType = "image/png",
                adminManaged = false,
            ),
        )

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(uploadsJson(admin.storageKey)),
        ).andExpect(status().isCreated)

        val saved: Pose = poseRepository.findAll().single()
        saved.mediaId shouldBe admin.id
        mediaRepository.findAllByStorageKeyIn(listOf(admin.storageKey)).single { it.adminManaged }.status shouldBe
            MediaStatus.UPLOADED
        mediaRepository.findById(copy.id!!).get().adminManaged shouldBe false
    }

    @Test
    @DisplayName("중복 storageKey 가 섞이면 400이고 아무것도 저장되지 않는다")
    fun duplicateStorageKeysStoreNothing() {
        val media: Media = seedMedia()
        mockMvc.perform(
            adminPost("/admin/pose")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"uploads":[
                        {"storageKey":"${media.storageKey}","headCount":"ONE","memo":null},
                        {"storageKey":"${media.storageKey}","headCount":"TWO","memo":null}
                    ]}""",
                ),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))

        poseRepository.count() shouldBe 0L
    }

    @Test
    fun missingStorageKeyInUploadReturnsInvalidParameter() {
        listOf("null", "\"\"", "\" \"").forEach { storageKey ->
            mockMvc.perform(
                adminPost("/admin/pose")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"uploads":[{"storageKey":$storageKey,"headCount":"ONE","memo":null}]}"""),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        }

        poseRepository.count() shouldBe 0L
    }

    @Test
    fun emptyUploadsAndOversizedMemoReturn400() {
        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content("""{"uploads":[]}"""),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON)
                .content("""{"uploads":[{"storageKey":"pose/a.png","headCount":"ONE","memo":"${"a".repeat(256)}"}]}"""),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))

        poseRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("이미지 교체 시 storageKey 의 미디어로 갱신된다")
    fun updatePoseMediaReplacesImage() {
        val pose: Pose = seedPose()
        val media: Media = seedMedia()

        mockMvc.perform(
            adminPatch("/admin/pose/{poseId}", pose.id!!)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"storageKey":"${media.storageKey}"}"""),
        ).andExpect(status().isOk)

        poseRepository.findById(pose.id!!).get().mediaId shouldBe media.id
        mediaRepository.findById(media.id!!).get().status shouldBe MediaStatus.UPLOADED
    }

    @Test
    fun missingMediaDoesNotCreatePose() {
        mockMvc.perform(
            adminPost("/admin/pose")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"uploads":[{"storageKey":"pose/missing.png","headCount":"ONE","memo":null}]}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))

        poseRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("일반 사용자 업로드 미디어는 관리자가 포즈에 연결할 수 없다")
    fun userMediaCannotBecomeAdminPose() {
        val user = AdminTestSession.createUser(userRepository)
        val ordinary = mediaRepository.save(
            Media(
                storageKey = "pose/ordinary-${System.nanoTime()}.png",
                ownerId = user.id!!,
                mediaType = DomainMediaType.POSE,
                contentType = "image/png",
            ),
        )

        mockMvc.perform(
            adminPost("/admin/pose")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"uploads":[{"storageKey":"${ordinary.storageKey}","headCount":"ONE"}]}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))
        poseRepository.count() shouldBe 0L
        mediaRepository.findById(ordinary.id!!).get().status shouldBe MediaStatus.INITIATED
    }

    @Test
    @DisplayName("storageKey 없이 교체를 요청하면 400이고 기존 이미지가 유지된다")
    fun updateWithoutStorageKeyReturns400() {
        val pose: Pose = seedPose()

        mockMvc.perform(
            adminPatch("/admin/pose/{poseId}", pose.id!!)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))

        poseRepository.findById(pose.id!!).get().mediaId shouldBe 10L
    }

    @Test
    @DisplayName("존재하지 않는 포즈를 교체하면 400 NOT_FOUND")
    fun updateMissingPoseReturnsNotFound() {
        val media: Media = seedMedia()
        // 없는 storageKey 가 함께 와도 포즈가 없다는 결과가 먼저다
        listOf(media.storageKey, "pose/missing.png").forEach { storageKey ->
            mockMvc.perform(
                adminPatch("/admin/pose/{poseId}", 99999L)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"storageKey":"$storageKey"}"""),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
        }
    }

    @Test
    @DisplayName("목록은 headCount 로 거르고 전체 건수·페이지 수를 함께 반환한다")
    fun getPosesFiltersByHeadCountAndCountsAll() {
        seedPose(mediaId = 1L)
        val latest: Pose = seedPose(mediaId = 2L)
        seedPose(mediaId = 3L, headCount = HeadCount.TWO)

        mockMvc.perform(get("/admin/pose").cookie(adminCookie).param("headCount", "ONE").param("size", "1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.headCount").value("ONE"))
            .andExpect(jsonPath("$.data.totalCount").value(2))
            .andExpect(jsonPath("$.data.totalPages").value(2))
            .andExpect(jsonPath("$.data.poses.length()").value(1))
            .andExpect(jsonPath("$.data.poses[0].id").value(latest.id!!))
    }

    @Test
    @DisplayName("목록은 업로드가 확인된 이미지의 storageKey 를 내려주고, 확인되지 않은 이미지는 null 이다")
    fun getPosesReturnsStorageKeyOnlyForUploadedMedia() {
        val uploaded: Media = seedMedia().also { it.markAsUploaded() }.let { mediaRepository.save(it) }
        val pending: Media = seedMedia()
        val withImage: Pose = seedPose(mediaId = uploaded.id!!)
        val withoutImage: Pose = seedPose(mediaId = pending.id!!)

        // 최신순이라 나중에 만든 withoutImage 가 먼저 온다
        mockMvc.perform(get("/admin/pose").cookie(adminCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.poses[0].id").value(withoutImage.id!!))
            .andExpect(jsonPath("$.data.poses[0].storageKey").value(nullValue()))
            .andExpect(jsonPath("$.data.poses[1].id").value(withImage.id!!))
            .andExpect(jsonPath("$.data.poses[1].storageKey").value(uploaded.storageKey))
            .andExpect(jsonPath("$.data.poses[0].mediaId").doesNotExist())
    }

    @Test
    @DisplayName("등록 시 relation·sourceKey 를 저장하고, 목록은 relation 으로 거르며 relation·sourceKey·createdAt 을 함께 내려준다")
    fun uploadPosesStoresRelationAndSourceKey() {
        seedPose(mediaId = 900L, headCount = HeadCount.TWO)
        val media: Media = seedMedia()

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(
                """{"uploads":[{"storageKey":"${media.storageKey}","headCount":"TWO","relation":"FRIEND","sourceKey":"friend_001"}]}""",
            ),
        ).andExpect(status().isCreated)

        val saved: Pose = poseRepository.findAll().single { it.mediaId == media.id }
        saved.relation shouldBe PoseRelation.FRIEND
        saved.sourceKey shouldBe "friend_001"

        mockMvc.perform(get("/admin/pose").cookie(adminCookie).param("relation", "FRIEND"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.totalCount").value(1))
            .andExpect(jsonPath("$.data.poses[0].id").value(saved.id!!))
            .andExpect(jsonPath("$.data.poses[0].relation").value("FRIEND"))
            .andExpect(jsonPath("$.data.poses[0].sourceKey").value("friend_001"))
            .andExpect(jsonPath("$.data.poses[0].createdAt").exists())
    }

    @Test
    @DisplayName("2인이 아닌 포즈에 relation 을 붙이면 요청 전체가 400 이다")
    fun uploadPosesRejectsRelationOnNonTwoHeadCount() {
        val media: Media = seedMedia()

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(
                """{"uploads":[{"storageKey":"${media.storageKey}","headCount":"ONE","relation":"COUPLE"}]}""",
            ),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        poseRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("sourceKey 형식이 틀리거나 요청 안에서 겹치면 400 이다")
    fun uploadPosesRejectsInvalidOrDuplicatedSourceKey() {
        val first: Media = seedMedia()
        val second: Media = seedMedia()

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(
                """{"uploads":[{"storageKey":"${first.storageKey}","headCount":"ONE","sourceKey":"bad key!"}]}""",
            ),
        ).andExpect(status().isBadRequest)
        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(
                """{"uploads":[{"storageKey":"${first.storageKey}","headCount":"ONE","sourceKey":"same"},
                    {"storageKey":"${second.storageKey}","headCount":"ONE","sourceKey":"same"}]}""",
            ),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        poseRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("이미 등록된 sourceKey 가 있으면 409 D-18 이고 포즈를 만들지 않으며 media 도 확인하지 않는다")
    fun uploadPosesRejectsRegisteredSourceKey() {
        poseRepository.save(Pose(userId = null, mediaId = 901L, headCount = HeadCount.ONE, sourceKey = "dup_key"))
        val media: Media = seedMedia()

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(
                """{"uploads":[{"storageKey":"${media.storageKey}","headCount":"ONE","sourceKey":"dup_key"}]}""",
            ),
        ).andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_POSE_SOURCE_KEY.code))
        poseRepository.count() shouldBe 1L
        mediaRepository.findById(media.id!!).get().status shouldBe MediaStatus.INITIATED
    }

    @Test
    @DisplayName("동시 등록으로 저장 단계에서 sourceKey UNIQUE 위반이 나도 409 D-18 이고 media 확인은 롤백된다")
    fun uploadPosesMapsConcurrentSourceKeyViolationToConflict() {
        doThrow(DataIntegrityViolationException("uk_pose_source_key")).`when`(poseService).saveAll(anyList())
        val media: Media = seedMedia()

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(
                """{"uploads":[{"storageKey":"${media.storageKey}","headCount":"ONE","sourceKey":"race_key"}]}""",
            ),
        ).andExpect(status().isConflict)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.CONFLICT_POSE_SOURCE_KEY.code))
        mediaRepository.findById(media.id!!).get().status shouldBe MediaStatus.INITIATED
    }

    @Test
    @DisplayName("삭제하면 행은 남고 목록에서 빠지며, 다시 삭제하면 NOT_FOUND 다")
    fun deletePoseSoftDeletesAndHidesFromList() {
        val pose: Pose = seedPose(mediaId = 902L)

        mockMvc.perform(delete("/admin/pose/{poseId}", pose.id!!).cookie(adminCookie))
            .andExpect(status().isOk)

        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM tb_pose WHERE id = ? AND deleted_at IS NOT NULL",
            Long::class.java,
            pose.id,
        ) shouldBe 1L
        mockMvc.perform(get("/admin/pose").cookie(adminCookie))
            .andExpect(jsonPath("$.data.totalCount").value(0))
        mockMvc.perform(delete("/admin/pose/{poseId}", pose.id!!).cookie(adminCookie))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.NOT_FOUND.code))
    }

    @Test
    @DisplayName("삭제된 포즈의 sourceKey 는 다시 등록할 수 있다")
    fun deletedPoseSourceKeyCanBeRegisteredAgain() {
        val deleted: Pose = poseRepository.save(
            Pose(userId = null, mediaId = 903L, headCount = HeadCount.ONE, sourceKey = "reuse_key"),
        )
        mockMvc.perform(delete("/admin/pose/{poseId}", deleted.id!!).cookie(adminCookie)).andExpect(status().isOk)
        val media: Media = seedMedia()

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(
                """{"uploads":[{"storageKey":"${media.storageKey}","headCount":"ONE","sourceKey":"reuse_key"}]}""",
            ),
        ).andExpect(status().isCreated)
    }

    @Test
    @DisplayName("ADMIN 이 아닌 사용자는 포즈를 삭제할 수 없다")
    fun deletePoseRequiresAdmin() {
        val pose: Pose = seedPose(mediaId = 904L)
        val userCookie: Cookie = AdminTestSession.login(sessions, AdminTestSession.createUser(userRepository)).cookie

        mockMvc.perform(delete("/admin/pose/{poseId}", pose.id!!).cookie(userCookie)).andExpect(status().isForbidden)
        poseRepository.existsById(pose.id!!) shouldBe true
    }

    @Test
    fun getPosesOverMaxSizeReturns400() {
        mockMvc.perform(get("/admin/pose").cookie(adminCookie).param("size", "101"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
    }

    @Test
    @DisplayName("비로그인은 401, ADMIN 이 아닌 사용자는 403 이다")
    fun poseEndpointsRequireAdmin() {
        mockMvc.perform(get("/admin/pose")).andExpect(status().isUnauthorized)

        val userCookie: Cookie = AdminTestSession.login(sessions, AdminTestSession.createUser(userRepository)).cookie
        mockMvc.perform(get("/admin/pose").cookie(userCookie)).andExpect(status().isForbidden)
        mockMvc.perform(
            post(
                "/admin/pose",
            ).cookie(userCookie).contentType(MediaType.APPLICATION_JSON).content(uploadsJson("pose/a.png")),
        ).andExpect(status().isForbidden)
        poseRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("한 번에 10건을 넘겨 등록하면 400이다")
    fun uploadOverMaxBatchReturns400() {
        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(
                uploadsJson(*Array(11) { "pose/$it.png" }),
            ),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        poseRepository.count() shouldBe 0L
    }

    @Test
    @DisplayName("다른 포즈가 쓰는 media 로 등록하면 400이고 아무것도 저장되지 않는다")
    fun uploadWithMediaInUseStoresNothing() {
        val used: Media = seedMedia()
        seedPose(mediaId = used.id!!)
        val fresh: Media = seedMedia()

        mockMvc.perform(
            adminPost(
                "/admin/pose",
            ).contentType(MediaType.APPLICATION_JSON).content(uploadsJson(fresh.storageKey, used.storageKey)),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        poseRepository.count() shouldBe 1L
        mediaRepository.findById(fresh.id!!).get().status shouldBe MediaStatus.INITIATED
    }

    @Test
    @DisplayName("다른 포즈가 쓰는 media 로 교체하면 400이고 기존 이미지가 유지된다")
    fun updateWithMediaInUseKeepsImage() {
        val pose: Pose = seedPose()
        val used: Media = seedMedia()
        seedPose(mediaId = used.id!!)

        mockMvc.perform(
            adminPatch(
                "/admin/pose/{poseId}",
                pose.id!!,
            ).contentType(MediaType.APPLICATION_JSON).content("""{"storageKey":"${used.storageKey}"}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.INVALID_PARAMETER.code))
        poseRepository.findById(pose.id!!).get().mediaId shouldBe 10L
    }

    @Test
    @DisplayName("교체할 media 의 S3 객체가 없으면 UPLOAD_FAILED 이고 기존 이미지가 유지된다")
    fun updateWithMissingStorageObjectRollsBack() {
        val pose: Pose = seedPose()
        val media: Media = seedMedia()
        doReturn(null).`when`(mediaStorage).inspect(anyString())

        mockMvc.perform(
            adminPatch(
                "/admin/pose/{poseId}",
                pose.id!!,
            ).contentType(MediaType.APPLICATION_JSON).content("""{"storageKey":"${media.storageKey}"}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))
        poseRepository.findById(pose.id!!).get().mediaId shouldBe 10L
        mediaRepository.findById(media.id!!).get().status shouldBe MediaStatus.INITIATED
    }

    @Test
    @DisplayName("S3 객체가 크기 상한을 넘으면 UPLOAD_FAILED 이고 media 는 INITIATED 로 남는다")
    fun uploadOverSizeLimitRollsBack() {
        val media: Media = seedMedia()
        doReturn(StoredObject(MediaService.ADMIN_UPLOAD_MAX_BYTES + 1, PNG_HEAD))
            .`when`(mediaStorage).inspect(anyString())

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(uploadsJson(media.storageKey)),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))
        poseRepository.count() shouldBe 0L
        mediaRepository.findById(media.id!!).get().status shouldBe MediaStatus.INITIATED
        verify(mediaStorage).deleteByKey(media.storageKey)
    }

    @Test
    @DisplayName("실제 바이트 형식이 선언한 Content-Type 과 다르면 UPLOAD_FAILED 이고 media 는 INITIATED 로 남는다")
    fun uploadWithMismatchedFormatRollsBack() {
        // image/png 로 선언한 media 에 webp 바이트가 올라간 경우
        val media: Media = seedMedia()
        doReturn(StoredObject(1024, WEBP_HEAD)).`when`(mediaStorage).inspect(anyString())

        mockMvc.perform(
            adminPost("/admin/pose").contentType(MediaType.APPLICATION_JSON).content(uploadsJson(media.storageKey)),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))
        poseRepository.count() shouldBe 0L
        mediaRepository.findById(media.id!!).get().status shouldBe MediaStatus.INITIATED
        verify(mediaStorage).deleteByKey(media.storageKey)
    }

    @Test
    @DisplayName("POSE 가 아닌 media 로 교체하면 UPLOAD_FAILED 이고 기존 이미지가 유지된다")
    fun updateWithNonPoseMediaRollsBack() {
        val pose: Pose = seedPose()
        val logo: Media = seedMedia(DomainMediaType.LOGO)

        mockMvc.perform(
            adminPatch(
                "/admin/pose/{poseId}",
                pose.id!!,
            ).contentType(MediaType.APPLICATION_JSON).content("""{"storageKey":"${logo.storageKey}"}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.resultCode").value(ResultCode.UPLOAD_FAILED.code))
        poseRepository.findById(pose.id!!).get().mediaId shouldBe 10L
    }

    companion object {
        private val PNG_HEAD = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        private val WEBP_HEAD = "RIFF".toByteArray() + byteArrayOf(0, 0, 0, 0) + "WEBP".toByteArray()
    }
}
