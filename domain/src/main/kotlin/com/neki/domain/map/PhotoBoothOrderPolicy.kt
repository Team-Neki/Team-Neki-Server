package com.neki.domain.map

import com.neki.domain.map.models.PhotoBoothKey
import com.neki.domain.map.models.PhotoBoothView

/**
 * fileName       : PhotoBoothOrderPolicy
 * author         : koo
 * date           : 2026. 12. 14.
 * description    : 지도 영역(polygon) 지점 목록의 정렬 규칙. 앱은 이 순서를 그대로 목록에 쓰고 다시 정렬하지 않는다.
 *   브랜드명 → 지점명 → 원천 키(platform, idx) 순이고, 사용자 위치를 받아 거리를 쟀으면 그 앞에 가까운 순을 둔다.
 *   사용자가 정한 브랜드(칩) 순서는 쓰지 않는다. 마지막을 원천 키로 고정해 같은 요청이면 늘 같은 순서다
 */
object PhotoBoothOrderPolicy {

    /** distances 가 비었으면(사용자 위치 없음) 거리 기준은 모두 같아 브랜드명부터 본다 */
    fun sort(booths: List<PhotoBoothView>, distances: Map<PhotoBoothKey, Int>): List<PhotoBoothView> =
        booths.sortedWith(
            compareBy(
                { distances[it.key] },
                { it.brandName },
                { it.branchName },
                { it.key.platform },
                { it.key.idx },
            ),
        )
}
