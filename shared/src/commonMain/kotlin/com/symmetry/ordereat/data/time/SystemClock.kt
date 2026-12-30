package com.symmetry.ordereat.data.time

import com.symmetry.ordereat.domain.repository.AppClock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** 日期一律以台北時間為準 */
internal val TAIPEI = TimeZoneContext.System.get("Asia/Taipei")

class SystemClock : AppClock {
    override fun today(): LocalDate = Clock.System.todayIn(TAIPEI)
    override fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
}
