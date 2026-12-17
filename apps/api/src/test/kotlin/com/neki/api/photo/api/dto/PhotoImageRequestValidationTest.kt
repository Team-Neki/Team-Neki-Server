package com.neki.api.photo.api.dto

import com.neki.domain.photo.models.UploadMethod
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import jakarta.validation.ConstraintViolation
import jakarta.validation.Validation
import jakarta.validation.Validator

/**
 * fileName       : PhotoImageRequestValidationTest
 * description    : memo 길이는 PostgreSQL VARCHAR(255) 와 같이 code point 로 센다.
 * 테스트 DB(H2)는 UTF-16 단위로 세므로 E2E 대신 검증기만 확인한다.
 * uploadMethod SHARE 거부와 공유 저장 token 필수도 검증기로 확인한다.
 */
class PhotoImageRequestValidationTest :
    FunSpec({

        val validator: Validator = Validation.buildDefaultValidatorFactory().validator
        // UTF-16 으로는 2, code point 로는 1
        val emoji = "😀"

        test("서로게이트 쌍 이모지 255개 memo 는 통과한다") {
            validator.validate(PhotoImageRequest.UpdatePhoto(memo = emoji.repeat(255), capturedAt = null))
                .shouldBeEmpty()
        }

        test("code point 256개 memo 는 거절한다") {
            validator.validate(PhotoImageRequest.UpdatePhoto(memo = emoji.repeat(256), capturedAt = null))
                .shouldHaveSize(1)
        }

        fun uploadWith(method: UploadMethod?): PhotoImageRequest.UploadPhoto = PhotoImageRequest.UploadPhoto(
            folderId = null,
            uploads = listOf(
                PhotoImageRequest.UploadPhoto.Item(mediaId = 1L, uploadMethod = method, memo = null, capturedAt = null),
            ),
        )

        test("사진 등록에 uploadMethod SHARE 를 보내면 uploads[0].uploadMethodAllowed 위반이다") {
            val violations: Set<ConstraintViolation<PhotoImageRequest.UploadPhoto>> =
                validator.validate(uploadWith(UploadMethod.SHARE))

            violations.shouldHaveSize(1)
            violations.single().propertyPath.toString() shouldBe "uploads[0].uploadMethodAllowed"
        }

        test("사진 등록에 QR, DIRECT_UPLOAD, null 은 통과한다") {
            listOf(UploadMethod.QR, UploadMethod.DIRECT_UPLOAD, null).forEach { method ->
                validator.validate(uploadWith(method)).shouldBeEmpty()
            }
        }

        test("공유 저장 token 이 비어 있으면 위반이다") {
            listOf(null, "", " ").forEach { token ->
                validator.validate(PhotoImageRequest.SaveSharedPhoto(token = token, folderId = null))
                    .shouldHaveSize(1)
            }
        }

        test("공유 저장 token 이 있으면 folderId 없이도 통과한다") {
            validator.validate(PhotoImageRequest.SaveSharedPhoto(token = "A".repeat(43), folderId = null))
                .shouldBeEmpty()
        }
    })
