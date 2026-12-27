package com.neki.domain.publication.external

import com.neki.domain.publication.models.PublicationFeature

/**
 * 발행 실행을 워크플로에 맡긴다. 요청만 접수하고 기다리지 않는다. 업로드 결과는 실행이 발행 이력에 남긴다.
 */
interface PublicationRunner {

    // 접수된 실행의 id. 접수에 실패하면 던진다
    fun requestPublish(feature: PublicationFeature, version: Int, actorId: Long?): String
}
