package com.neki.domain.media.models

import java.io.InputStream

/**
 * 스토리지 객체를 통째로 받지 않고 연 스트림과 그 크기.
 * 다 읽거나 닫아야 스토리지 커넥션이 풀로 돌아가므로, 받은 쪽이 content 를 닫는다.
 */
class StoredObjectStream(val size: Long, val content: InputStream)
