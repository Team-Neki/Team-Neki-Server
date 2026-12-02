package com.neki.domain.media

import com.neki.domain.media.models.StoredObject
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class StoredObjectTest :
    FunSpec({
        val webp = "RIFF".toByteArray() + byteArrayOf(0x24, 0x10, 0, 0) + "WEBP".toByteArray()
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

        test("선언한 형식의 매직 넘버와 맞으면 true") {
            StoredObject(100, webp).hasSignatureOf("image/webp") shouldBe true
            StoredObject(100, png).hasSignatureOf("image/png") shouldBe true
            StoredObject(100, jpeg).hasSignatureOf("image/jpeg") shouldBe true
        }

        test("webp 로 선언하고 png·jpeg 바이트를 올리면 false") {
            StoredObject(100, png).hasSignatureOf("image/webp") shouldBe false
            StoredObject(100, jpeg).hasSignatureOf("image/webp") shouldBe false
        }

        test("RIFF 이지만 WEBP 가 아닌 컨테이너(e.g. WAVE)는 false") {
            val wave = "RIFF".toByteArray() + byteArrayOf(0, 0, 0, 0) + "WAVE".toByteArray()
            StoredObject(100, wave).hasSignatureOf("image/webp") shouldBe false
        }

        test("앞부분이 판별 길이보다 짧거나 모르는 형식이면 false") {
            StoredObject(4, "RIFF".toByteArray()).hasSignatureOf("image/webp") shouldBe false
            StoredObject(0, ByteArray(0)).hasSignatureOf("image/png") shouldBe false
            StoredObject(100, webp).hasSignatureOf("image/gif") shouldBe false
        }
    })
