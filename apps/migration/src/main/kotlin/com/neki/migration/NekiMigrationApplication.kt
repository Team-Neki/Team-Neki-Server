package com.neki.migration

import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import kotlin.system.exitProcess

// 공유 DB 에 migrate 하는 유일한 프로세스다. api(staging·prod)·admin·batch 는 validate 만 한다.
// 기동하면 Boot 의 Flyway 자동 설정이 modules/postgres 의 db/migration 을 적용하고 종료한다.
// 실패하면 기동 예외로 0 이 아닌 코드로 끝나 k8s Job 이 Failed 가 된다.
// GitOps 의 Job 으로 실행한다 (.github/workflows/deploy-migration-{staging,prod}.yml).
// 접속 정보 복호화에 필요한 jasypt 설정만 더 스캔한다.
@SpringBootApplication(scanBasePackages = ["com.neki.migration", "com.neki.config.jasypt"])
class NekiMigrationApplication

fun main(args: Array<String>) {
    exitProcess(SpringApplication.exit(runApplication<NekiMigrationApplication>(*args)))
}
