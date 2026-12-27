package com.neki.batch.notification.job

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.batch.core.JobParameters
import org.springframework.batch.core.JobParametersBuilder

/**
 * fileName       : RunIdOnlyIncrementerTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : RunIdOnlyIncrementer 가 run.id 만 이월하고 businessDate 같은 다른 파라미터는 버리는지 확인한다
 */
class RunIdOnlyIncrementerTest {

    private val incrementer: RunIdOnlyIncrementer = RunIdOnlyIncrementer()

    @Test
    @DisplayName("직전 파라미터의 run.id 만 1 올리고 businessDate 는 이월하지 않는다")
    fun givenPreviousParameters_whenGetNext_thenOnlyRunIdCarried() {
        // given
        val previous: JobParameters = JobParametersBuilder()
            .addString("businessDate", "2026-06-18")
            .addLong(RunIdOnlyIncrementer.RUN_ID_KEY, 3L)
            .toJobParameters()

        // when
        val next: JobParameters = incrementer.getNext(previous)

        // then
        next.getLong(RunIdOnlyIncrementer.RUN_ID_KEY) shouldBe 4L
        next.getString("businessDate").shouldBeNull()
        next.parameters.size shouldBe 1
    }

    @Test
    @DisplayName("직전 파라미터가 없으면 run.id 는 1 이다")
    fun givenNull_whenGetNext_thenRunIdOne() {
        // when
        val next: JobParameters = incrementer.getNext(null)

        // then
        next.getLong(RunIdOnlyIncrementer.RUN_ID_KEY) shouldBe 1L
    }

    @Test
    @DisplayName("직전 파라미터에 run.id 가 없으면 run.id 는 1 이다")
    fun givenNoRunId_whenGetNext_thenRunIdOne() {
        // given
        val previous: JobParameters = JobParametersBuilder().addString("businessDate", "2026-06-18").toJobParameters()

        // when
        val next: JobParameters = incrementer.getNext(previous)

        // then
        next.getLong(RunIdOnlyIncrementer.RUN_ID_KEY) shouldBe 1L
        next.parameters.size shouldBe 1
    }
}
