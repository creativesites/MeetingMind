package com.craftflowtechnologies.meetingmind.core.ui.mm.glow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter
import com.craftflowtechnologies.meetingmind.core.billing.ClosedTesting
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import kotlinx.coroutines.delay

/**
 * Glow's state for the screen it is on: the managed service's usage (UsageMeter), closed testing, and a
 * clock that ticks each minute. The first time a home shows, it asks the service once for fresh numbers
 * (UsageMeter.refresh is safe without a network: the last known state stays).
 */
@Composable
fun rememberAiTime(): AiTime {
    val context = LocalContext.current.applicationContext
    val usage by UsageMeter.state.collectAsState()
    val testing = ClosedTesting.allAccess
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(MINUTE_MS)
            value = System.currentTimeMillis()
        }
    }
    LaunchedEffect(Unit) { UsageMeter.refresh(context) }
    return remember(usage, testing, now / MINUTE_MS) { AiTime.from(usage, testing, now) }
}

private const val MINUTE_MS = 60_000L
