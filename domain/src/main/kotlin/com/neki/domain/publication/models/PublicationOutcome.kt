package com.neki.domain.publication.models

/**
 * 발행 이력의 result 컬럼 값. 이름이 Result 로 끝나면 application DTO 로 오인되므로 Outcome 으로 둔다.
 */
enum class PublicationOutcome {
    SUCCESS,
    FAILURE,
}
