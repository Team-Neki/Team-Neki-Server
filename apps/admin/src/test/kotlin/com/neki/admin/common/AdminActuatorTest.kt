package com.neki.admin.common

import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/**
 * description    : Prometheus 수집과 probe 경로만 세션 없이 열리는지 확인한다 (BACKEND-291)
 */
@SpringBootTest
@AutoConfigureMockMvc
// 테스트는 기본으로 지표 export 를 끄므로 prometheus 엔드포인트를 확인하려면 켠다
@AutoConfigureObservability
@ActiveProfiles("test")
class AdminActuatorTest {

    @Autowired
    lateinit var mvc: MockMvc

    @Test
    @DisplayName("prometheus 는 세션 없이 열리고 API 대시보드와 섞이지 않게 application=neki-admin 태그를 단다")
    fun prometheusIsOpenAndTaggedAsAdmin() {
        mvc.perform(get("/actuator/prometheus"))
            .andExpect(status().isOk)
            .andExpect(content().string(containsString("application=\"neki-admin\"")))
    }

    @Test
    @DisplayName("probe 용 health 는 세션 없이 열린다")
    fun healthProbeIsOpen() {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk)
    }

    @Test
    @DisplayName("그 밖의 actuator 경로는 기본 거부다")
    fun otherActuatorPathsStayClosed() {
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized)
    }
}
