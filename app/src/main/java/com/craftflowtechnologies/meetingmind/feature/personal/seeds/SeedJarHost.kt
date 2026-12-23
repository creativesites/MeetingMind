package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import com.craftflowtechnologies.meetingmind.feature.world.ui.SeedJarWorld
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale

/**
 * Where the seed jar gets its data: wires [SeedJarViewModel] to [SeedJarScreen], and the phone's
 * tilt to the jar (only while the screen is showing and the phone's animations are on).
 */
@Composable
fun SeedJarHost(
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onCaptureIdea: () -> Unit,
    modifier: Modifier = Modifier,
    onSayIdea: () -> Unit = onCaptureIdea
) {
    val viewModel: SeedJarViewModel = viewModel()
    val state by viewModel.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf(SeedTab.IDEAS) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val animate = rememberSystemAnimationScale() > 0f

    SeedJarWorld(
        ideas = state.ideas,
        toSort = state.toSort.size,
        onOpen = onOpenNote,
        onPlant = onCaptureIdea,
        onSay = onSayIdea,
        onBack = onBack
    ) {
        val tilt = rememberJarTilt(enabled = animate && tab == SeedTab.IDEAS)
        SeedJarScreen(
            state = state.copy(tab = tab, selectedIdeaId = selectedId),
            onBack = onBack,
            onOpenNote = onOpenNote,
            onCaptureIdea = onCaptureIdea,
            onSayIdea = onSayIdea,
            onTab = { tab = it },
            // Tapping the lifted seed again puts it back.
            onSelectIdea = { selectedId = if (selectedId == it) null else it },
            onMove = { noteId, space -> viewModel.moveTo(noteId, space) },
            onKeep = { viewModel.keepHere(it) },
            onMakeTask = { viewModel.makeTask(it) },
            tilt = tilt.value,
            canTilt = tilt.available,
            animate = animate,
            modifier = modifier
        )
    }
}

/** The phone's side to side tilt, smoothed, from -1 to 1. Listens only while [enabled]. */
internal class JarTilt(val available: Boolean) {
    var value by mutableFloatStateOf(0f)
}

@Composable
private fun rememberJarTilt(enabled: Boolean): JarTilt {
    val context = LocalContext.current
    val sensors = remember { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val sensor = remember { sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val tilt = remember { JarTilt(available = sensor != null) }
    DisposableEffect(enabled, sensor) {
        if (!enabled || sensors == null || sensor == null) {
            tilt.value = 0f
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // x is positive when the left side is down; the seeds roll toward the low side.
                val raw = (-event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                val next = tilt.value + (raw - tilt.value) * 0.15f
                // Small wobbles are not worth a frame.
                if (kotlin.math.abs(next - tilt.value) > 0.004f) tilt.value = next
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sensors.unregisterListener(listener) }
    }
    return tilt
}
