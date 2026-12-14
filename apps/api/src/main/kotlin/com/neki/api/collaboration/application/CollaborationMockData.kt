package com.neki.api.collaboration.application

import com.neki.api.collaboration.api.dto.CollaborationRequest
import com.neki.api.collaboration.api.dto.CollaborationResponse.GetCollaboration.SourceType
import com.neki.api.collaboration.api.dto.CollaborationResponse.StatusType
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * fileName       : CollaborationMockData
 * author         : koo
 * date           : 2026. 12. 13.
 * description    : 클라이언트 선개발용 콜라보 mock 데이터. 수집 데이터 연동(BACKEND-279) 시 이 파일을 지우고
 *                  유스케이스를 Query/Result + 도메인 포트로 바꾼다.
 */
internal object CollaborationMockData {

    data class Item(
        val id: Long,
        val name: String,
        val brandId: Long,
        val brandName: String,
        val brandLogoKey: String,
        val startDate: LocalDateTime?,
        val endDate: LocalDateTime?,
        val imageKeys: List<String>,
        val description: String?,
        val sourceUrl: String?,
        val sourceType: SourceType?,
    ) {
        fun status(now: LocalDateTime): StatusType = when {
            startDate != null && now.isBefore(startDate) -> StatusType.UPCOMING
            endDate != null && now.isAfter(endDate) -> StatusType.END
            else -> StatusType.ONGOING
        }

        fun isNew(now: LocalDateTime): Boolean =
            startDate != null && !now.isBefore(startDate) && now.isBefore(startDate.plusDays(7))

        /** stg S3 의 디자인 이미지를 /file/image 로 내려준다. 이미지가 없는 브랜드는 picsum 임시 이미지 */
        fun imageUrls(serverUrl: String): List<String> = imageKeys.map { "$serverUrl/file/image/$it" }
            .ifEmpty { (1..(id % 3 + 1)).map { "https://picsum.photos/seed/neki-collab-$id-$it/600/800" } }

        /** 브랜드 전체 조회와 같은 /file/image 경로. 로고 키는 stg S3 기준 */
        fun brandImageUrl(serverUrl: String): String = "$serverUrl/file/image/$brandLogoKey"
    }

    // TB_BRAND 초기 데이터(V3)와 같은 ID
    private val brandLogoKeys: Map<Long, String> = mapOf(
        1L to "logo/PHOTOISM_LOGO_v2.png",
        2L to "logo/LIFEFOURCUTS_LOGO_v2.png",
        3L to "logo/PHOTOGRAY_LOGO_v2.png",
        4L to "logo/PHOTOSIGNATURE_LOGO_v2.png",
        5L to "logo/HARUFILM_LOGO_v2.png",
        8L to "logo/MONO_MANSION_LOGO_v2.png",
    )

    // 기획 디자인(콜라보 탭)의 이미지를 stg S3 collaboration/mock/ 에 올려 두었다. 브랜드별로 돌려 쓴다
    private val brandImageKeys: Map<Long, List<String>> = mapOf(
        1L to listOf("collaboration/mock/lovelive-superstar.jpg", "collaboration/mock/sulbing.jpg"),
        2L to listOf(
            "collaboration/mock/orix-buffaloes.jpg",
            "collaboration/mock/cut-four-cut-season2.jpg",
            "collaboration/mock/name-four-cut-season2.jpg",
        ),
        3L to listOf("collaboration/mock/kcon-la-2026.jpg"),
        8L to listOf("collaboration/mock/bonobono.jpg"),
    )

    val brands: Map<Long, String> = mapOf(
        1L to "포토이즘",
        2L to "인생네컷",
        3L to "포토그레이",
        4L to "포토시그니처",
        5L to "하루필름",
        8L to "모노맨션",
    )

    // 매 호출마다 오늘 기준으로 다시 만든다. 서버가 오래 떠 있어도 상태 분포가 유지된다
    private fun items(): List<Item> = listOf(
        // id, brandId, 이름, 시작(오늘 기준 일), 종료(오늘 기준 일), 원문, 대표 이미지
        // 1~7 은 기획 디자인의 콜라보. 날짜는 진행 중·NEW·곧 종료·예정·종료가 고루 나오게 잡았다
        seed(1, 1, "포토이즘 × 러브라이브! 슈퍼스타!!", -3, 25, SourceType.INSTAGRAM, "collaboration/mock/lovelive-superstar.jpg"),
        seed(2, 2, "인생네컷 × 오릭스 버팔로즈", -40, null, SourceType.INSTAGRAM, "collaboration/mock/orix-buffaloes.jpg"),
        seed(3, 2, "인생네컷 절단네컷 시즌2", -2, 30, SourceType.INSTAGRAM, "collaboration/mock/cut-four-cut-season2.jpg"),
        seed(4, 3, "포토그레이 × KCON LA 2026", -20, 3, SourceType.WEB, "collaboration/mock/kcon-la-2026.jpg"),
        seed(5, 1, "포토이즘 × 설빙 한정판 프레임", 5, 35, SourceType.INSTAGRAM, "collaboration/mock/sulbing.jpg"),
        seed(6, 2, "인생네컷 이름네컷 시즌2", -60, -10, SourceType.WEB, "collaboration/mock/name-four-cut-season2.jpg"),
        seed(7, 8, "모노맨션 × 보노보노 스페셜 프레임", -1, 20, SourceType.INSTAGRAM, "collaboration/mock/bonobono.jpg"),
        seed(8, 3, "가을 단풍 프레임", -60, -10, SourceType.WEB),
        seed(9, 4, "할로윈 유령 프레임", -50, -40, SourceType.INSTAGRAM),
        seed(10, 5, "여름 바다 프레임", -150, -100, SourceType.WEB),
        seed(11, 1, "인디 밴드 공연 기념 프레임", -6, null, SourceType.INSTAGRAM),
        seed(12, 2, "웹툰 캐릭터 콜라보", -30, 3, SourceType.WEB),
        seed(13, 3, "반려동물 사진전 프레임", 2, 16, SourceType.INSTAGRAM),
        seed(14, 4, "대학 축제 한정 프레임", -90, -80, null),
        seed(15, 5, "봄꽃 벚꽃 프레임", -250, -220, SourceType.WEB),
        seed(16, 1, "e스포츠 팀 응원 프레임", -15, 45, SourceType.INSTAGRAM),
        seed(17, 2, "레트로 게임 콜라보", -2, 28, SourceType.WEB),
        seed(18, 3, "독립영화제 콜라보", 20, 50, SourceType.INSTAGRAM),
        seed(19, 4, "아이돌 데뷔 기념 프레임", -40, -5, SourceType.INSTAGRAM),
        seed(20, 5, "눈 오는 날 감성 프레임", -4, 30, null),
        seed(21, 1, "동화 일러스트 프레임", -8, 22, SourceType.WEB),
        seed(22, 2, "카페 브랜드 콜라보", -25, 5, SourceType.INSTAGRAM),
        seed(23, 3, "사진작가 초대전 프레임", 40, 70, SourceType.WEB),
        seed(24, 4, "추석 한복 프레임", -100, -85, SourceType.INSTAGRAM),
        seed(25, 5, "기간 미정 상시 콜라보", null, null, null),
    )

    private val statusOrder: List<StatusType> = listOf(StatusType.ONGOING, StatusType.UPCOMING, StatusType.END)

    fun findById(id: Long): Item? = items().find { it.id == id }

    /** filterGroup 을 적용하고 DEFAULT 정렬한다. 필터끼리는 AND, 한 필터 안의 값끼리는 OR. */
    fun filter(filterGroup: CollaborationRequest.FilterGroup, now: LocalDateTime): List<Item> {
        val brandIds: Set<Long> = filterGroup.brandFilter?.brands.orEmpty().map { it.brandId }.toSet()
        val statuses: Set<StatusType> = filterGroup.statusFilter?.statuses.orEmpty().map { it.type }.toSet()
        val excludeIds: Set<Long> = filterGroup.excludeCollaborationFilter?.collaborations.orEmpty()
            .map { it.collaborationId }
            .toSet()

        // ponytail: sortFilter 는 DEFAULT 하나뿐이라 분기하지 않는다. 정렬 기준이 늘면 여기서 분기
        return items()
            .filter { it.id !in excludeIds }
            .filter { brandIds.isEmpty() || it.brandId in brandIds }
            .filter { statuses.isEmpty() || it.status(now) in statuses }
            .sortedWith(
                compareBy<Item> { statusOrder.indexOf(it.status(now)) }
                    .thenByDescending { it.startDate }
                    .thenByDescending { it.id },
            )
    }

    private fun seed(
        id: Long,
        brandId: Long,
        name: String,
        startOffsetDays: Long?,
        endOffsetDays: Long?,
        sourceType: SourceType?,
        mainImageKey: String? = null,
    ): Item {
        val today: LocalDate = LocalDate.now()
        val pool: List<String> = brandImageKeys[brandId].orEmpty()
        val main: String? = mainImageKey ?: pool.getOrNull((id % pool.size.coerceAtLeast(1)).toInt())
        return Item(
            id = id,
            name = name,
            brandId = brandId,
            brandName = brands.getValue(brandId),
            brandLogoKey = brandLogoKeys.getValue(brandId),
            startDate = startOffsetDays?.let { today.plusDays(it).atStartOfDay() },
            endDate = endOffsetDays?.let { today.plusDays(it).atTime(23, 59, 59) },
            imageKeys = listOfNotNull(main) + pool.filter { it != main },
            description = "${brands.getValue(brandId)} 에서 진행하는 $name 입니다.\n매장 키오스크에서 프레임을 선택해 촬영할 수 있어요.",
            sourceUrl = when (sourceType) {
                SourceType.INSTAGRAM -> "https://www.instagram.com/p/mock$id/"
                SourceType.WEB -> "https://example.com/collaborations/$id"
                null -> null
            },
            sourceType = sourceType,
        )
    }
}
