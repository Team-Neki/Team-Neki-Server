package com.neki.domain.photo.models

/**
 * fileName       : UploadMethod
 * author         : koo
 * date           : 2026. 3. 15. 오후 10:26
 * description    : 사진 업로드 방식
 */
enum class UploadMethod {
    QR,
    DIRECT_UPLOAD,
    SHARE, // 공유 링크로 받은 사진 저장. POST /api/photos 로는 보낼 수 없다
}
