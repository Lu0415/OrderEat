package com.symmetry.ordereat.presentation.common

import com.symmetry.ordereat.data.time.TAIPEI
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

fun formatPrice(amount: Int): String = "$$amount"

private val TIME_FORMAT = LocalDateTime.Format {
    monthNumber()
    char('/')
    day()
    char(' ')
    hour()
    char(':')
    minute()
}

/** 台北時間，例如 12/29 14:20 */
fun formatTime(millis: Long): String =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(TAIPEI).format(TIME_FORMAT)
