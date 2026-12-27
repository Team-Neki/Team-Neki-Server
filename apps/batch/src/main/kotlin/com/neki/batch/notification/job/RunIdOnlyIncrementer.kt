package com.neki.batch.notification.job

import org.springframework.batch.core.JobParameters
import org.springframework.batch.core.JobParametersBuilder
import org.springframework.batch.core.JobParametersIncrementer

/**
 * fileName       : RunIdOnlyIncrementer
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 직전 실행의 run.id 만 이월해 1 올린다. 다른 파라미터는 이월하지 않는다.
 *
 *   RunIdIncrementer 는 직전 실행 파라미터 전부를 복사하고 run.id 만 올린다. Spring Batch 5.2 의
 *   JobParametersBuilder.getNextJobParameters(Boot JobLauncherApplicationRunner 가 기동 시 호출)가 그 결과 위에
 *   커맨드라인 파라미터를 병합하므로, businessDate 를 빼고 기동해도 직전 날짜로 조용히 다시 돈다
 *   (중복 방지로 no-op 이거나 직전 실행에서 남은 대상에게 부분 발송). 알림 Job 은 이 incrementer 로 run.id 만 이월해
 *   businessDate 누락이 항상 Job FAILED 가 되게 한다. 커맨드라인 파라미터는 여전히 이 결과 위에 병합된다.
 *   searchIndexJob 의 RunIdIncrementer 도 같은 이월 성질이 있으나 이번 범위 밖이다.
 */
class RunIdOnlyIncrementer : JobParametersIncrementer {

    override fun getNext(parameters: JobParameters?): JobParameters {
        val previousRunId: Long = parameters?.getLong(RUN_ID_KEY) ?: 0L
        return JobParametersBuilder().addLong(RUN_ID_KEY, previousRunId + 1).toJobParameters()
    }

    companion object {
        const val RUN_ID_KEY = "run.id"
    }
}
