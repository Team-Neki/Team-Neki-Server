package com.neki.domain.publication.external

/**
 * 발행 본문을 올리는 객체 저장소 (S3).
 */
interface PublicationStorage {

    // 같은 키면 덮어쓴다. sha256 은 사용자 메타데이터(x-amz-meta-sha256)로 붙는다
    fun put(key: String, body: ByteArray, contentType: String, sha256: String)

    // 객체의 sha256 메타데이터. 객체가 없거나 메타데이터가 없으면 null
    fun headSha256(key: String): String?
}
