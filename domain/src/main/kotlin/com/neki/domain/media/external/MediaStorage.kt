package com.neki.domain.media.external

import com.neki.domain.media.models.MediaRef
import com.neki.domain.media.models.MediaStorageUploadTicket
import com.neki.domain.media.models.StoredObject
import com.neki.domain.media.models.StoredObjectStream

interface MediaStorage {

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
