package com.neki.batch.notification.infra.client

import com.neki.domain.notification.client.PhotoClient
import com.neki.domain.photo.repository.PhotoImageRepository
import org.springframework.stereotype.Component
import java.time.LocalDateTime

/**
 * fileName       : NotificationPhotoClient
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 정기 알림 대상 선정용 PhotoClient 구현. batch 에는 UseCase 계층이 없어 provider(photo) 의
 *   repository 포트(PhotoImageRepository)를 직접 호출한다(docs/layering-policy.md 의 apps/batch 예외).
 *   선례는 BuildSearchCardsTasklet 의 BrandRepository 직접 주입이다.
 *   반환은 소비 도메인 타입(Long, LocalDateTime)이라 provider 엔티티가 밖으로 나가지 않는다.
 *   userIds 는 동의자 한 페이지라 IN 파라미터는 NotificationReaderConfig.PAGE_SIZE(100) 이하다.
 */
@Component
class NotificationPhotoClient(private val photoImageRepository: PhotoImageRepository) : PhotoClient {

    override fun findUserIdsUploadedBetween(
        userIds: Collection<Long>,
        start: LocalDateTime,
        endExclusive: LocalDateTime,
    ): Set<Long> = photoImageRepository.findUserIdsUploadedBetween(userIds, start, endExclusive)

    override fun findLastUploadedAtIfUploadedBetween(
        userIds: Collection<Long>,
        start: LocalDateTime,
        endExclusive: LocalDateTime,
    ): Map<Long, LocalDateTime> = photoImageRepository.findLastUploadedAtIfUploadedBetween(userIds, start, endExclusive)
}
