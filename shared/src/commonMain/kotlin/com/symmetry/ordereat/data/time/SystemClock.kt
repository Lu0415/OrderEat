package com.symmetry.ordereat.data.time

import com.symmetry.ordereat.domain.repository.AppClock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** 日期一律以台北時間為準 */
class SystemClock : AppClock {
    private val zone = TimeZoneContext.System.get("Asia/Taipei")
    override fun today(): LocalDate = Clock.System.todayIn(zone)
    override fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
}
