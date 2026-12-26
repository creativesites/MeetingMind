package com.craftflowtechnologies.meetingmind.feature.youtube

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.craftflowtechnologies.meetingmind.core.youtube.ParsedYouTubeUrl
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLive
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLiveFeed
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoment
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeSource

/** Opens the study view for the video behind a recording. Null where there is nowhere to go (previews, tests). */
val LocalStudyVideo = androidx.compose.runtime.staticCompositionLocalOf<((meetingId: String) -> Unit)?> { null }

/** What the processing screen shows for a video: watching, then the moments, or why it failed. */
@Composable
internal fun YouTubeProcessing(
    meetingId: String,
    video: ParsedYouTubeUrl,
    title: String,
    progressPercent: Int,
    stepTitle: String,
    error: String?,
    needsSetup: Boolean,
    moments: List<YouTubeMoment>?,
    onMinimise: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onSetUp: () -> Unit,
    onKept: (List<YouTubeMoment>) -> Unit
) {
    val context = LocalContext.current
    val feed by YouTubeLiveFeed.all.collectAsState()
    val live = feed[meetingId] ?: YouTubeLive()
    val name = live.title ?: title.ifBlank { "Your video" }
    when {
        moments != null -> YouTubeMomentsDeck(name, moments, onPlay = { YouTubeSource.open(context, video, it) }, onDone = onKept)
        error != null -> YouTubeFailed(video.videoId, name, error, needsSetup, onRetry, onSetUp, onKeep = onMinimise)
        else -> YouTubeWatching(video.videoId, name, live, progressPercent, stepTitle, onMinimise, onStop)
    }
}
