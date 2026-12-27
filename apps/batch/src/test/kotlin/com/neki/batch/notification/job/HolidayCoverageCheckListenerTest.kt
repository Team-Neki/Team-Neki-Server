package com.neki.batch.notification.job

import com.neki.domain.notification.repository.HolidayRepository
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.batch.core.JobExecution
import org.springframework.batch.core.JobInstance
import org.springframework.batch.core.JobParameters
import org.springframework.batch.core.JobParametersBuilder
import java.time.LocalDate

/**
 * fileName       : HolidayCoverageCheckListenerTest
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 공휴일 시드 소진 판정(마지막 공휴일 <= businessDate + 60일)과 beforeJob 이 Job 을 멈추지 않는지 확인한다
 */
class HolidayCoverageCheckListenerTest {

    private lateinit var holidayRepository: HolidayRepository
    private lateinit var listener: HolidayCoverageCheckListener

    private val businessDate: LocalDate = LocalDate.of(2026, 6, 18)

    @BeforeEach
    fun setUp() {
        holidayRepository = mockk()
        listener = HolidayCoverageCheckListener(holidayRepository)
    }

    private fun jobExecution(parameters: JobParameters): JobExecution =
        JobExecution(JobInstance(1L, NotificationJobConfig.HOLIDAY_EXPLORE_JOB), parameters)

    @Test
    @DisplayName("마지막 공휴일이 businessDate + 60일이면 소진 임박이다(경계 포함)")
    fun givenLatestOnBoundary_whenCheck_thenRunningOut() {
        // given
        every { holidayRepository.findLatestHolidayDate() } returns businessDate.plusDays(60)

        // when & then
        listener.isRunningOut(businessDate) shouldBe true
    }

    @Test
    @DisplayName("마지막 공휴일이 businessDate + 61일이면 소진 임박이 아니다")
    fun givenLatestAfterBoundary_whenCheck_thenNotRunningOut() {
        // given
        every { holidayRepository.findLatestHolidayDate() } returns businessDate.plusDays(61)

        // when & then
        listener.isRunningOut(businessDate) shouldBe false
    }

    @Test
    @DisplayName("공휴일 행이 없으면 소진 임박이다")
    fun givenNoHoliday_whenCheck_thenRunningOut() {
        // given
        every { holidayRepository.findLatestHolidayDate() } returns null

        // when & then
        listener.isRunningOut(businessDate) shouldBe true
    }

    @Test
    @DisplayName("businessDate 파라미터가 없으면 저장소를 조회하지 않고 예외도 없다")
    fun givenNoBusinessDate_whenBeforeJob_thenNoop() {
        // given
        val execution: JobExecution = jobExecution(JobParameters())

        // when & then
        shouldNotThrowAny { listener.beforeJob(execution) }
        verify(exactly = 0) { holidayRepository.findLatestHolidayDate() }
    }

    @Test
    @DisplayName("소진 임박이어도 WARN 만 남기고 예외를 던지지 않는다")
    fun givenRunningOut_whenBeforeJob_thenNoException() {
        // given
        every { holidayRepository.findLatestHolidayDate() } returns null
        val execution: JobExecution = jobExecution(
            JobParametersBuilder()
                .addString(NotificationJobConfig.PARAM_BUSINESS_DATE, businessDate.toString())
                .toJobParameters(),
        )

        // when & then
        shouldNotThrowAny { listener.beforeJob(execution) }
        verify(exactly = 1) { holidayRepository.findLatestHolidayDate() }
    }
}
