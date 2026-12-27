package com.neki.core.code

/**
 * fileName       : ResultCode
 * author         : darren
 * date           : 2025. 12. 12. 13:25
 * description    :
 */
enum class ResultCode(val code: String, val message: String) {

    SUCCESS("D-0", "OK"),

    ERROR("D-99", "일시적인 오류가 발생했어요."),
    INVALID_PARAMETER("D-01", "입력값이 올바르지 않습니다."),
    ALREADY_SIGNUP("D-02", "이미 회원가입된 계정입니다."),
    NOT_FOUND_USER("D-03", "가입된 계정이 없습니다."),
    NOT_FOUND("D-04", "데이터를 찾을 수 없습니다."),
    ALREADY_REQUEST("D-05", "이미 처리된 요청입니다."),
    UPLOAD_FAILED("D-06", "파일 업로드에 실패했습니다."),
    CONFLICT_FOLDER("D-07", message = "해당하는 폴더가 존재합니다."),
    REQUIRED_TERMS_NOT_AGREED("D-08", "필수 약관에 동의해주세요."),
    NO_MORE_RANDOM_POSE("D-09", "더 이상 추천할 포즈가 없습니다."),
    CANNOT_UPDATE_REQUIRED_TERM("D-10", "필수 약관은 변경할 수 없습니다."),
    PUSH_NOT_CONFIGURED("D-11", "푸시 알림이 설정되지 않았습니다."),
    PUSH_SEND_FAILED("D-12", "푸시 알림 발송에 실패했습니다."),
    CONFLICT_BRAND("D-13", "이미 존재하는 브랜드입니다."),
    INVALID_PAGINATION("D-14", "페이지 조회 조건이 올바르지 않습니다."),
    LOG_SEND_FAILED("D-15", "로그 전송에 실패했습니다. 잠시 후 다시 시도해주세요."),
    LOG_PAYLOAD_TOO_LARGE("D-16", "로그 크기가 제한을 초과했습니다. 배치를 나눠 다시 보내주세요."),
    BRAND_IN_USE("D-17", "지점이나 검색 색인이 참조 중인 브랜드라 삭제할 수 없습니다."),
    CONFLICT_POSE_SOURCE_KEY("D-18", "이미 등록된 포즈 원본 키(sourceKey)가 포함되어 있습니다."),
    SHARE_NOT_FOUND("D-19", "공유 링크를 찾을 수 없습니다."),
    SHARE_EXPIRED("D-20", "만료되었거나 더 이상 볼 수 없는 공유 링크입니다."),
    CONFLICT_DICTIONARY_TERM("D-21", "카테고리에 이미 등록된 키워드 또는 변형어가 있습니다."),
    CONFLICT_DICTIONARY_CATEGORY_NAME("D-22", "이미 있는 카테고리 이름입니다."),
    DICTIONARY_CATEGORY_NOT_EMPTY("D-23", "키워드가 있는 카테고리는 삭제할 수 없습니다."),
    PUBLICATION_REQUEST_FAILED("D-24", "발행 실행 요청에 실패했습니다."),
    CONFLICT_DICTIONARY_KEYWORD_MODIFIED("D-25", "다른 요청이 먼저 수정하거나 삭제한 키워드입니다. 다시 불러온 뒤 시도해 주세요."),

    ACCESS_DENIED_ERROR("D-995", "토큰 권한이 없습니다."),
    MISSING_TOKEN_ERROR("D-996", "토큰이 존재하지 않습니다."),
    EXPIRED_TOKEN_ERROR("D-997", "토큰이 만료되었습니다."),
    INVALID_TOKEN_ERROR("D-998", "토큰이 올바르지 않습니다."),
    SECURITY_ERROR("D-999", "인증에 실패하였습니다."),
}
