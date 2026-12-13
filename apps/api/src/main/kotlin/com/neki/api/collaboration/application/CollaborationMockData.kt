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
        val imageCount: Int,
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

        fun imageUrls(): List<String> = (1..imageCount).map { "https://picsum.photos/seed/neki-collab-$id-$it/600/800" }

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
    )

    val brands: Map<Long, String> = mapOf(
        1L to "포토이즘",
        2L to "인생네컷",
        3L to "포토그레이",
        4L to "포토시그니처",
        5L to "하루필름",
    )

    // 매 호출마다 오늘 기준으로 다시 만든다. 서버가 오래 떠 있어도 상태 분포가 유지된다
    private fun items(): List<Item> = listOf(
        // id, brandId, 이름, 시작(오늘 기준 일), 종료(오늘 기준 일), 원문
        seed(1, 1, "겨울 눈사람 한정 프레임", -3, 25, SourceType.INSTAGRAM),
        seed(2, 2, "크리스마스 트리 프레임", -10, 14, SourceType.WEB),
        seed(3, 3, "흑백 필름 아티스트 콜라보", -20, 40, SourceType.INSTAGRAM),
        seed(4, 4, "연말 파티 스티커 프레임", -1, 20, SourceType.INSTAGRAM),
        seed(5, 5, "신년 해돋이 프레임", 5, 35, SourceType.WEB),
        seed(6, 1, "캐릭터 일러스트 작가 콜라보", 12, 60, SourceType.INSTAGRAM),
        seed(7, 2, "밸런타인 하트 프레임", 30, 75, null),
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
        val exceptIds: Set<Long> = filterGroup.exceptCollaborationFilter?.collaborations.orEmpty()
            .map { it.collaborationId }
            .toSet()

        // ponytail: sortFilter 는 DEFAULT 하나라 order 는 무시한다. 정렬 기준이 늘면 여기서 분기
        return items()
            .filter { it.id !in exceptIds }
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
    ): Item {
        val today: LocalDate = LocalDate.now()
        return Item(
            id = id,
            name = name,
            brandId = brandId,
            brandName = brands.getValue(brandId),
            brandLogoKey = brandLogoKeys.getValue(brandId),
            startDate = startOffsetDays?.let { today.plusDays(it).atStartOfDay() },
            endDate = endOffsetDays?.let { today.plusDays(it).atTime(23, 59, 59) },
            imageCount = (id % 3 + 1).toInt(),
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
