package com.neki.api.e2e.pose

import com.neki.core.code.ResultCode
import com.neki.domain.pose.models.HeadCount
import com.neki.domain.pose.models.Pose
import com.neki.domain.user.models.User
import io.restassured.RestAssured
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles

/**
 * description    : 어드민이 soft delete 한 포즈가 앱 조회에서 빠지는지 확인한다 (BACKEND-295)
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DeletedPoseE2ETest : PoseE2ETestBase() {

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

    private fun createDeletedPose(): Pose {
        val pose: Pose = createPose(userId = testUser.id!!, mediaId = createMedia(ownerId = testUser.id!!).id!!)
        createScrapPose(userId = testUser.id!!, poseId = pose.id!!)
        pose.softDelete()
        return poseRepository.save(pose)
    }

    @Test
    @DisplayName("삭제된 포즈는 목록과 전체 건수에서 빠진다")
    fun givenDeletedPose_whenGetPoses_thenExcluded() {
        val alive: Pose = createPose(userId = testUser.id!!, mediaId = createMedia(ownerId = testUser.id!!).id!!)
        createDeletedPose()

        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .`when`()
            .get("/api/poses")
            .then()
            .statusCode(HttpStatus.OK.value())
            .body("data.items", hasSize<Int>(1))
            .body("data.items[0].poseId", equalTo(alive.id!!.toInt()))
            .body("data.totalCount", equalTo(1))
    }

    @Test
    @DisplayName("삭제된 포즈의 상세 조회는 NOT_FOUND 다")
    fun givenDeletedPose_whenGetPose_thenNotFound() {
        val deleted: Pose = createDeletedPose()

        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .`when`()
            .get("/api/poses/${deleted.id}")
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body("resultCode", equalTo(ResultCode.NOT_FOUND.code))
    }

    @Test
    @DisplayName("V50 partial unique index: 삭제된 포즈의 sourceKey 는 새 포즈가 쓸 수 있고, 살아있는 포즈끼리는 겹칠 수 없다")
    fun givenDeletedPoseWithSourceKey_whenSameKeyInserted_thenOnlyAliveRowsAreUnique() {
        val mediaId: Long = createMedia(ownerId = testUser.id!!).id!!
        val deleted: Pose = createPose(userId = testUser.id!!, mediaId = mediaId, sourceKey = "v50_key")
        deleted.softDelete()
        poseRepository.saveAndFlush(deleted)

        createPose(userId = testUser.id!!, mediaId = createMedia(ownerId = testUser.id!!).id!!, sourceKey = "v50_key")

        assertThatThrownBy {
            poseRepository.saveAndFlush(
                Pose(
                    userId = testUser.id!!,
                    mediaId = createMedia(ownerId = testUser.id!!).id!!,
                    headCount = HeadCount.ONE,
                    sourceKey = "v50_key",
                ),
            )
        }.isInstanceOf(DataIntegrityViolationException::class.java)
    }

    @Test
    @DisplayName("스크랩 행은 남지만 삭제된 포즈는 스크랩 목록과 건수에서 빠진다")
    fun givenScrappedPoseDeleted_whenGetScrapPoses_thenExcludedButScrapRowKept() {
        createDeletedPose()

        RestAssured.given()
            .header("Authorization", "Bearer $accessToken")
            .`when`()
            .get("/api/poses/scrap")
            .then()
            .statusCode(HttpStatus.OK.value())
            .body("data.items", hasSize<Int>(0))
            .body("data.totalCount", equalTo(0))
        assertThat(scrapPoseRepository.count()).isEqualTo(1L)
    }
}
