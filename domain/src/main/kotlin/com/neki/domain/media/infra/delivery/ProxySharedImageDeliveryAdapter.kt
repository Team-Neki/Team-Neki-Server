package com.neki.domain.media.infra.delivery

import com.neki.domain.media.external.SharedImageDelivery
import com.neki.domain.media.models.Media
import com.neki.domain.media.models.MediaKey
import com.neki.domain.media.models.SharedImageContent
import com.neki.domain.media.service.MediaBinaryService
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * fileName       : ProxySharedImageDeliveryAdapter
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : 공유 이미지를 서버가 직접 읽어 내려주는 전달 방식.
 *
 * 전달 방식(서버 프록시 / CloudFront signed URL 리다이렉트)의 교체점이라 external/SharedImageDelivery 뒤에 둔다.
 * 프록시 구현은 /file/image 와 같은 읽기 경로(MediaBinaryService)를 쓰고, Content-Type 도 같은 기준(storageKey 확장자)으로 정한다.
 * CloudFront 구현은 storageKey 만으로 서명 URL 을 만든다.
 */
@Component
class ProxySharedImageDeliveryAdapter(private val mediaBinaryService: MediaBinaryService) : SharedImageDelivery {

    override fun deliver(media: Media, validFor: Duration): SharedImageContent = SharedImageContent.Binary(
        bytes = mediaBinaryService.getBinary(media),
        contentType = MediaKey.resolveContentType(media.storageKey),
    )
}
