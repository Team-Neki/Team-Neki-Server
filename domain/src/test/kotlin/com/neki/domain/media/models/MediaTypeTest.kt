package com.neki.domain.media.models

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.Duration

class MediaTypeTest :
    FunSpec({

        // prefix 가 없으면 MediaBinaryService 가 캐시 없이 요청마다 S3 에서 읽는다
        test("콜라보 이미지 키는 24시간 캐시 대상이다") {
            val type: MediaType? = MediaType.fromObjectKey("collaboration/0a1b-q80.webp")

            type shouldBe MediaType.COLLABORATION
            type?.cacheTtl shouldBe Duration.ofHours(24)
        }
    })
