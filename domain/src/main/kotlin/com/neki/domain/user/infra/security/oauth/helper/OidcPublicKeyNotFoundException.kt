package com.neki.domain.user.infra.security.oauth.helper

/**
 * fileName       : OidcPublicKeyNotFoundException
 * description    : ID 토큰 헤더의 kid 가 공개키 목록에 없을 때 던진다
 *
 * provider 가 키를 회전해 캐시된 공개키가 낡았을 때 생긴다. 공개키를 다시 받으면 풀리는 유일한 검증 실패라
 * OidcTokenValidatorAdapter 는 이 예외에만 캐시를 비우고 재검증한다. 만료, iss/aud 불일치, 서명 오류 같은
 * 나머지 실패는 BusinessException 으로 바로 끝난다.
 * 어댑터 밖으로 내보내지 않는다. 재검증에서도 나면 어댑터가 BusinessException(INVALID_TOKEN_ERROR) 로 바꾼다.
 */
class OidcPublicKeyNotFoundException(val kid: String) : RuntimeException("OIDC public key not found for kid: $kid")
