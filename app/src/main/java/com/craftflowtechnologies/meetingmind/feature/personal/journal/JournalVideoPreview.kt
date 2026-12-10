package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.content.Context
import android.graphics.Matrix
import android.net.Uri
import android.os.PowerManager
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import java.io.File

/**
 * Which video polaroid is showing its live preview: the most visible one on screen, if at least
 * [MIN_SEEN] of it shows. Only one plays at a time, so a page of videos stays calm and light.
 */
internal object VideoPreviews {
    const val MIN_SEEN = 0.6f
    val seen = mutableStateMapOf<String, Float>()

    fun chosen(): String? = seen.entries.filter { it.value >= MIN_SEEN }.maxByOrNull { it.value }?.key

    /** Previews play only with the phone's animations on and battery saver off. */
    fun allowed(context: Context, motion: Boolean): Boolean =
        motion && (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode != true
}

/**
 * A short, muted, looping preview of a video, over its first frame, while it is the most visible
 * video on screen and the app is in front. Off with reduced motion or battery saver; the first
 * frame shows instead. Tapping the polaroid still opens it full screen, with sound.
 */
@Composable
internal fun LiveVideoPreview(id: String, path: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val motion = rememberSystemAnimationScale() > 0f
    val allowed = remember(motion, path) { VideoPreviews.allowed(context, motion) && File(path).exists() }
    val isChosen by remember(id) { derivedStateOf { VideoPreviews.chosen() == id } }
    var resumed by remember { mutableStateOf(true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val o = LifecycleEventObserver { _, _ -> resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(o)
        onDispose { lifecycle.removeObserver(o) }
    }
    DisposableEffect(id) { onDispose { VideoPreviews.seen.remove(id) } }
    Box(
        modifier.onGloballyPositioned { c ->
            val h = c.size.height
            // boundsInWindow is clipped by the scrolling page, so this is the part on screen.
            VideoPreviews.seen[id] = if (h > 0) (c.boundsInWindow().height / h).coerceIn(0f, 1f) else 0f
        }
    ) {
        if (allowed && isChosen && resumed) PreviewPlayer(path)
    }
}

@Composable
private fun PreviewPlayer(path: String) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(400), label = "preview")
    val player = remember(path) {
        runCatching {
            ExoPlayer.Builder(context).build().apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ALL
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
                prepare()
                playWhenReady = true
            }
        }.getOrNull()
    } ?: return
    var view by remember { mutableStateOf<TextureView?>(null) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { shown = true }
            override fun onVideoSizeChanged(videoSize: VideoSize) { view?.let { centerCrop(it, videoSize) } }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    AndroidView(
        factory = { ctx -> TextureView(ctx).also { tv -> view = tv; player.setVideoTextureView(tv) } },
        update = { tv -> centerCrop(tv, player.videoSize) },
        modifier = Modifier.fillMaxSize().alpha(alpha)
    )
}

/** Fills the square like the first frame does (cropped, not stretched). */
private fun centerCrop(view: TextureView, size: VideoSize) {
    val vw = view.width.toFloat()
    val vh = view.height.toFloat()
    val w = size.width * size.pixelWidthHeightRatio
    val h = size.height.toFloat()
    if (vw <= 0f || vh <= 0f || w <= 0f || h <= 0f) return
    val scale = maxOf(vw / w, vh / h)
    view.setTransform(Matrix().apply { setScale(w * scale / vw, h * scale / vh, vw / 2f, vh / 2f) })
}
