plugins {
    id("org.springframework.boot")
}

dependencies {
    // db/migration SQL, application-postgres.yaml, Flyway·드라이버를 가져온다
    implementation(project(":modules:postgres"))
    // 접속 정보가 ENC(...) 로 암호화돼 있다
    implementation(project(":modules:jasypt"))

    testImplementation("org.flywaydb:flyway-core")
    testRuntimeOnly("org.testcontainers:postgresql")
}

tasks.jar { enabled = false }
tasks.bootJar { layered { enabled = true } }
