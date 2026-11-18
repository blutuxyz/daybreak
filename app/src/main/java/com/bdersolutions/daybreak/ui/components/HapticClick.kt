package com.bdersolutions.daybreak.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.bdersolutions.daybreak.data.haptics.HapticEvent
import com.bdersolutions.daybreak.ui.haptics.LocalHaptics

/**
 * A click handler that plays [event] first, for buttons and rows that had no feedback. Use `TAP` for a button,
 * `SELECT` for a tab, chip or option, `ERROR` only from a failure path. Do not wrap a click that already plays
 * its own effect (a sent message, a toggle): the two would play one after the other.
 */
@Composable
fun hapticClick(event: HapticEvent = HapticEvent.TAP, onClick: () -> Unit): () -> Unit {
    val haptics = LocalHaptics.current
    val latest by rememberUpdatedState(onClick)
    return remember(haptics, event) {
        {
            haptics.perform(event)
            latest()
        }
    }
}

/** Plays the sheet-open effect once when a bottom sheet enters the composition; put it right before the sheet. */
@Composable
fun SheetOpenHaptic() {
    val haptics = LocalHaptics.current
    androidx.compose.runtime.LaunchedEffect(Unit) { haptics.perform(HapticEvent.SHEET_OPEN) }
}
