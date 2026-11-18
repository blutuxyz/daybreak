package com.bdersolutions.daybreak.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * The last value that was not null. An error line that animates out keeps showing its text while it leaves,
 * instead of going blank first: show `rememberLastNonNull(error)` inside the `AnimatedVisibility`.
 */
@Composable
fun <T : Any> rememberLastNonNull(value: T?): T? {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    return last
}
