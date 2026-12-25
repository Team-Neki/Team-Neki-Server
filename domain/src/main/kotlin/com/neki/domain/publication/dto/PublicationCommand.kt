package com.neki.domain.publication.dto

import com.neki.domain.publication.models.PublicationFeature

object PublicationCommand {
    /**
     * null 인 값은 바꾸지 않는다. prefix 를 바꿔도 바로 올리지 않고 다음 수동 발행이나 스케줄 실행이 새 prefix 에 쓴다.
     */
    data class UpdateSettings(
        val feature: PublicationFeature,
        val s3Prefix: String?,
        val scheduleEnabled: Boolean?,
        val scheduleIntervalMinutes: Int?,
    )

    data class CreateVersion(val feature: PublicationFeature, val note: String?, val createdBy: Long)

    data class Publish(val feature: PublicationFeature, val version: Int, val actorId: Long)
}
