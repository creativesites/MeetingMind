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
    // The store answers first after a purchase; the AI service follows within seconds (it is asked fresh then).
    val owned by com.craftflowtechnologies.meetingmind.core.billing.Billing.gateway.entitlements.collectAsState()
    return remember(usage, testing, now / MINUTE_MS, owned) { withStorePlan(AiTime.from(usage, testing, now), owned.effective(now)) }
}

private const val MINUTE_MS = 60_000L

/**
 * When Google Play says the person pays but the AI service hasn't caught up yet, Glow already shows the plan (gold,
 * PRO). The hours appear once the service answers: until then the time is "not known", never a wrong number.
 */
internal fun withStorePlan(t: AiTime, owned: com.craftflowtechnologies.meetingmind.core.billing.Entitlements): AiTime =
    if (owned.isPaid && !t.isPaid && t.mood != com.craftflowtechnologies.meetingmind.core.usage.GlowMood.TESTING)
        t.copy(isPaid = true, planLabel = owned.plan.label, mood = com.craftflowtechnologies.meetingmind.core.usage.GlowMood.UNKNOWN, known = false)
    else t
