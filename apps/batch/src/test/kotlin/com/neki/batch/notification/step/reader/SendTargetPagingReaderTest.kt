package com.neki.batch.notification.step.reader

import com.neki.domain.notification.models.SendTarget
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * fileName       : SendTargetPagingReaderTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : SendTargetPagingReader 의 소진·커서 판정 단위 테스트. 소진과 커서가 걸러진 결과가 아니라
 *                  원시 페이지 기준인지 확인한다. 가짜 source 는 원시 user_id 목록과 통과 집합으로 페이지를 만들고 호출을 기록한다
 */
class SendTargetPagingReaderTest {

    /** 원시 동의자 user_id(오름차순) 중 passing 에 든 것만 대상으로 돌려준다 */
    private class FakeSource(private val rawUserIds: List<Long>, private val passing: Set<Long>) :
        SendTargetPageSource {
        val calls: MutableList<Pair<Long, Int>> = mutableListOf()

        override fun fetch(afterUserId: Long, limit: Int): SendTargetPage {
            calls.add(afterUserId to limit)
            val raw: List<Long> = rawUserIds.filter { id: Long -> id > afterUserId }.take(limit)
            return SendTargetPage(
                targets = raw.filter { id: Long -> id in passing }.map { id: Long -> SendTarget(id, "token-$id") },
                scannedCount = raw.size,
                lastScannedUserId = raw.lastOrNull(),
            )
        }
    }

    private fun readAll(reader: SendTargetPagingReader): List<Long> =
        generateSequence { reader.read() }.map { target: SendTarget -> target.userId }.toList()

    @Test
    @DisplayName("꽉 찬 원시 페이지가 전부 걸러져도 끝내지 않고 다음 페이지의 대상을 읽는다")
    fun givenFullyFilteredFullPage_whenRead_thenContinuesToNextPage() {
        // given
        val source: FakeSource = FakeSource(rawUserIds = (1L..5L).toList(), passing = setOf(4L))
        val reader: SendTargetPagingReader = SendTargetPagingReader(3, source)

        // when
        val read: List<Long> = readAll(reader)

        // then
        read shouldContainExactly listOf(4L)
    }

    @Test
    @DisplayName("다음 fetch 의 커서는 원시 페이지 마지막 user_id 다")
    fun givenFilteredPage_whenRead_thenCursorIsLastRawUserId() {
        // given: 첫 페이지 [10, 20, 30] 에서 10 만 통과
        val source: FakeSource = FakeSource(rawUserIds = listOf(10L, 20L, 30L, 40L), passing = setOf(10L, 40L))
        val reader: SendTargetPagingReader = SendTargetPagingReader(3, source)

        // when
        val read: List<Long> = readAll(reader)

        // then
        read shouldContainExactly listOf(10L, 40L)
        source.calls shouldContainExactly listOf(0L to 3, 30L to 3)
    }

    @Test
    @DisplayName("원시 페이지가 pageSize 보다 짧으면 더 fetch 하지 않는다")
    fun givenShortPage_whenRead_thenNoMoreFetch() {
        // given
        val source: FakeSource = FakeSource(rawUserIds = listOf(1L, 2L), passing = setOf(1L, 2L))
        val reader: SendTargetPagingReader = SendTargetPagingReader(3, source)

        // when
        val read: List<Long> = readAll(reader)

        // then
        read shouldContainExactly listOf(1L, 2L)
        source.calls.size shouldBe 1
    }

    @Test
    @DisplayName("첫 원시 페이지가 비면 null 이다")
    fun givenEmptyFirstPage_whenRead_thenNull() {
        // given
        val source: FakeSource = FakeSource(rawUserIds = emptyList(), passing = emptySet())
        val reader: SendTargetPagingReader = SendTargetPagingReader(3, source)

        // when & then
        reader.read().shouldBeNull()
        source.calls.size shouldBe 1
    }

    @Test
    @DisplayName("정확히 pageSize 건이면 다음 빈 페이지를 확인하고 끝낸다")
    fun givenExactlyPageSize_whenRead_thenEndsAfterEmptyPage() {
        // given
        val source: FakeSource = FakeSource(rawUserIds = listOf(1L, 2L, 3L), passing = setOf(1L, 2L, 3L))
        val reader: SendTargetPagingReader = SendTargetPagingReader(3, source)

        // when
        val read: List<Long> = readAll(reader)

        // then
        read shouldContainExactly listOf(1L, 2L, 3L)
        source.calls shouldContainExactly listOf(0L to 3, 3L to 3)
    }

    @Test
    @DisplayName("소진된 뒤에는 read 를 반복해도 null 이고 fetch 하지 않는다")
    fun givenExhausted_whenReadAgain_thenNullWithoutFetch() {
        // given
        val source: FakeSource = FakeSource(rawUserIds = listOf(1L), passing = setOf(1L))
        val reader: SendTargetPagingReader = SendTargetPagingReader(3, source)
        readAll(reader)
        val callsAfterExhausted: Int = source.calls.size

        // when & then
        reader.read().shouldBeNull()
        reader.read().shouldBeNull()
        source.calls.size shouldBe callsAfterExhausted
    }

    @Test
    @DisplayName("empty() 리더는 첫 read 부터 null 이다")
    fun givenEmptyReader_whenRead_thenNull() {
        // when & then
        SendTargetPagingReader.empty().read().shouldBeNull()
    }
}
