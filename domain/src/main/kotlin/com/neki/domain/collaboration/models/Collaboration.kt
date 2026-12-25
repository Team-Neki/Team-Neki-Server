package com.neki.domain.collaboration.models

import java.time.LocalDate

/**
 * fileName       : Collaboration
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 노출할 콜라보. Workflow 가 쓰는 TB_COLLABORATION 을 관리자 값까지 반영해 읽은 값이다.
 *   name, description 은 관리자 값이 있으면 그 값이고, startOn, endOn 은 admin_period_override 면 관리자 기간이다.
 *   status, isNew 는 조회 시점의 오늘(KST)로 계산한 값이다
 */
data class Collaboration(
    val id: Long,
    val brandId: Long,
    /** COALESCE(admin_title, title). Workflow 가 모든 행에 title 을 채우지만 컬럼은 NULL 허용이다 */
    val name: String?,
    val description: String?,
    val startOn: LocalDate?,
    val endOn: LocalDate?,
    val status: CollaborationStatus,
    val isNew: Boolean,
    val sourceUrl: String,
    val sourceType: CollaborationSourceType,
    /** image_order 순. 첫 장이 대표 이미지이며 이미지가 없는 콜라보는 조회하지 않아 비어 있지 않다 */
    val imageKeys: List<String>,
)
