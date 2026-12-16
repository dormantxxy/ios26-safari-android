package com.ios26.safari.util

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** 契约 §1.2：ISO 8601 UTC，精度到秒 */
private val UTC_SECONDS: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC)

fun nowIso(): String = UTC_SECONDS.format(Instant.now())

fun Instant.toIsoString(): String = UTC_SECONDS.format(this)

fun parseIso(value: String): Instant? =
    try {
        Instant.parse(value.trim())
    } catch (_: Exception) {
        null
    }
