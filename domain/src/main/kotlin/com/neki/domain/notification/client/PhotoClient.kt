package com.neki.domain.notification.client

import java.time.LocalDateTime

/**
 * fileName       : PhotoClient
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 정기 알림 대상 선정에 필요한 사진 업로드 정보를 photo 도메인에서 조회한다.
 *   대상 조회는 동의자 페이지(user_id 묶음)를 먼저 읽고 이 인터페이스로 거르므로 모두 userIds 를 IN 으로 받는다.
 *   삭제된 사진은 제외한다. 구현체는 소비 앱(apps/batch)의 infra/client 에 둔다.
 */
interface PhotoClient {

    /** userIds 중 [start, endExclusive) 에 사진을 올린 user_id */
    fun findUserIdsUploadedBetween(
        userIds: Collection<Long>,
        start: LocalDateTime,
        endExclusive: LocalDateTime,
    ): Set<Long>

    /**
     * userIds 중 [start, endExclusive) 에 사진을 올린 유저마다 마지막 업로드 시각(상한 없음).
     * 그 구간에 올리지 않은 유저는 키가 없다. 대상 판정과 마지막 업로드를 한 쿼리로 얻는다
     */
    fun findLastUploadedAtIfUploadedBetween(
        userIds: Collection<Long>,
        start: LocalDateTime,
        endExclusive: LocalDateTime,
    ): Map<Long, LocalDateTime>
}
