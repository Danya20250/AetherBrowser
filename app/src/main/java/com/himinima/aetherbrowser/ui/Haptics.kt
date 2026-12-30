package com.himinima.aetherbrowser.ui

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.himinima.aetherbrowser.data.Settings

@Composable
fun Modifier.hapticClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val feedback = LocalHapticFeedback.current
    return this.clickable(enabled = enabled) {
        if (enabled && Settings.hapticsEnabled) {
            runCatching { feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        }
        onClick()
    }
}
