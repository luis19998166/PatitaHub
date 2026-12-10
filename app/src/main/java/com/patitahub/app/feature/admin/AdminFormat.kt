package com.patitahub.app.feature.admin

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** `dd/MM/yyyy` en la zona indicada (por defecto la del teléfono). */
fun formatDate(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
    DATE_FORMAT.format(instant.atZone(zone))
