package com.bdersolutions.daybreak.ui.components

import android.text.format.DateFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A date formatter in the order and punctuation of [locale], from a skeleton of the fields wanted (`EEEMMMd`,
 * `yMMdd`, with `H` for a 24-hour clock). A hand-written pattern such as `d. MMM` is German word order and read
 * oddly in English ("Tue, 18. Nov"); the best pattern for the language gives "Tue, Nov 18" and keeps German as is.
 */
fun localizedDate(skeleton: String, locale: Locale = Locale.getDefault()): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
