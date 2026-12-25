package com.neki.api.search.infra.client

import com.neki.api.brand.application.GetVisibleBrandIdsUseCase
import com.neki.domain.brand.dto.BrandQuery
import com.neki.domain.search.client.BrandClient
import org.springframework.stereotype.Component

/**
 * fileName       : SearchBrandClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : monolithic architecture brand client
 */
@Component
class SearchBrandClient(private val getVisibleBrandIdsUseCase: GetVisibleBrandIdsUseCase) : BrandClient {

    override fun findVisibleBrandIds(ids: List<Long>?): List<Long> =
        getVisibleBrandIdsUseCase.execute(BrandQuery.GetVisibleBrandIds(ids))
}
