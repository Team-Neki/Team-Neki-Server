package com.neki.api.collaboration.infra.client

import com.neki.api.map.application.GetBrandUseCase
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.map.dto.MapQuery
import org.springframework.stereotype.Component

/**
 * fileName       : CollaborationMapClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : monolithic architecture map client. 브랜드 전체 조회(GetBrandUseCase)를 그대로 써서
 *   삭제·비노출 브랜드를 같은 기준으로 거르고 로고 storageKey 를 받는다
 * - map service 분리 시 OpenFeign, EventPublisher/Consumer로 변경
 */
@Component
class CollaborationMapClient(private val getBrandUseCase: GetBrandUseCase) : MapClient {

    override fun findBrands(userId: Long): List<CollaborationBrand> =
        getBrandUseCase.execute(MapQuery.GetBrand(userId)).map {
            CollaborationBrand(id = it.id, name = it.name, logoStorageKey = it.storageKey)
        }
}
