package com.wasimaster.wmchroma.compat

import java.util.TimeZone

internal actual fun utcOffsetMinutes(millis: Long): Int = TimeZone.getDefault().getOffset(millis) / 60_000
