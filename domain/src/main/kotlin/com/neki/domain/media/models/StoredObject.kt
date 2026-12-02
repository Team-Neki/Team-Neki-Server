package com.neki.domain.media.models

/**
 * 스토리지에 올라간 객체의 크기와 앞부분.
 * presigned PUT 은 Content-Type 헤더만 서명하므로, 실제 바이트가 선언한 형식인지는 앞부분의 매직 넘버로 확인한다.
 */
class StoredObject(val size: Long, private val head: ByteArray) {

    fun hasSignatureOf(contentType: String): Boolean = when (contentType) {
        "image/webp" -> matchesAt(0, RIFF) && matchesAt(8, WEBP)
        "image/png" -> matchesAt(0, PNG)
        "image/jpeg" -> matchesAt(0, JPEG)
        else -> false
    }

    private fun matchesAt(offset: Int, signature: ByteArray): Boolean =
        head.size >= offset + signature.size && signature.indices.all { head[offset + it] == signature[it] }

    companion object {
        // 형식 판별에 읽는 앞부분 길이. WebP 가 가장 길다 ("RIFF" + 파일 크기 4바이트 + "WEBP")
        const val HEAD_BYTES = 12

        private val RIFF = "RIFF".toByteArray(Charsets.US_ASCII)
        private val WEBP = "WEBP".toByteArray(Charsets.US_ASCII)
        private val PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        private val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    }
}
