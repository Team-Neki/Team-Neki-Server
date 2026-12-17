package com.neki.domain.notification.infra.persist.jpa

import com.neki.domain.notification.models.Holiday
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDate

/**
 * fileName       : JpaHolidayRepository
 * author         : darren
 * date           : 2026. 12. 14.
 * description    : 공휴일 JPA Repository
 */
interface JpaHolidayRepository : JpaRepository<Holiday, Long> {

    fun findAllByDateBetweenOrderByDateAscIdAsc(from: LocalDate, to: LocalDate): List<Holiday>

    fun findFirstByOrderByDateDesc(): Holiday?
}
