package com.neki.domain.media.external

import com.neki.domain.media.models.MediaRef
import com.neki.domain.media.models.MediaStorageUploadTicket
import com.neki.domain.media.models.StoredObject
import com.neki.domain.media.models.StoredObjectStream

interface MediaStorage {

    /**
     * 지우려는 행을 제외하고, 같은 storage_key 를 쓰는 TB_MEDIA 행 중 status <> 'DELETED' 인 행이 하나도 없을 때만 호출할 것
     * (공유 저장으로 여러 소유자가 같은 key 를 쓴다). 운영 호출부는 MediaService.confirmAdminUploads
     * (검증 실패한 미등록 INITIATED 관리자 객체)뿐이다. local 프로필 MediaTestController 는 제외.
     */
    fun deleteByKey(key: String)

    fun findByKey(key: String): String

    fun fetchBinaryByKey(key: String): ByteArray

    // 객체를 heap 에 받지 않고 스트림으로 연다. 받은 쪽이 스트림을 닫아야 한다
    fun openBinaryByKey(key: String): StoredObjectStream

    fun findAll(prefix: String): List<MediaRef>

    fun exists(key: String): Boolean

    // 객체 크기와 형식 판별용 앞부분(StoredObject.HEAD_BYTES). 객체가 없으면 null
    fun inspect(key: String): StoredObject?

    fun generateUploadTicket(key: String, contentType: String): MediaStorageUploadTicket
}
