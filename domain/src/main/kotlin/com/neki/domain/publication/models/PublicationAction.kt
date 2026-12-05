package com.neki.domain.publication.models

enum class PublicationAction {
    // 수동 발행. 활성 버전과 같은 버전을 다시 올리는 경우도 포함
    PUBLISH,

    // 활성 버전보다 낮은 버전으로 수동 발행
    ROLLBACK,

    // 스케줄러가 S3 에 없거나 내용이 다른 활성 버전을 다시 올림
    SCHEDULED,
}
