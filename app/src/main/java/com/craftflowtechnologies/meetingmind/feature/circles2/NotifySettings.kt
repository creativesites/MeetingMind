package com.craftflowtechnologies.meetingmind.feature.circles2

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.CircleNotify
import com.craftflowtechnologies.meetingmind.core.circles2.CircleNotifyMode
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesRepository
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesResult
import com.craftflowtechnologies.meetingmind.core.circles2.DataState
import com.craftflowtechnologies.meetingmind.core.circles2.NotifyCat
import com.craftflowtechnologies.meetingmind.core.circles2.NotifyPrefs
import com.craftflowtechnologies.meetingmind.core.circles2.QuietHours
import com.craftflowtechnologies.meetingmind.core.circles2.SharedPrefsPushTokenStore
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// ---------------------------------------------------------------------------------------------------------------
// State
// ---------------------------------------------------------------------------------------------------------------

/** What the notification settings screens show. [prefs] already includes changes still being saved. */
data class NotifySettingsUi(
    val loading: Boolean = true,
    val prefs: NotifyPrefs = NotifyPrefs.DEFAULT,
    val saving: Boolean = false,
    /** The last save failed: the switches went back to what is stored, and this says so with a Retry. */
    val error: String? = null,
    /** Read-only: settings couldn't be loaded (offline with no copy, or Circles not connected). */
    val loadError: String? = null
)

/**
 * Circles notification settings. Changes show at once and are saved in order (the newest wins); a failed save puts
 * the switches back and offers Retry. The stored settings arrive live from `users/{uid}.notify`, so a change made on
 * another device shows here too.
 */
class NotifySettingsViewModel(private val repo: CirclesRepository) : ViewModel() {
    /** The settings as I've set them here, waiting for the stored copy to catch up. Null when nothing is pending. */
    private val desired = MutableStateFlow<NotifyPrefs?>(null)
    private val saving = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)
    private val mutex = Mutex()
    private var retry: (() -> Unit)? = null

    val state: StateFlow<NotifySettingsUi> = combine(repo.notifyPrefs(), desired, saving, error) { stored, want, busy, err ->
        val server = (stored as? DataState.Ready)?.value
        // Once the stored settings equal what I asked for, nothing is pending any more.
        if (want != null && server == want && !busy) desired.value = null
        NotifySettingsUi(
            loading = stored is DataState.Loading && want == null,
            prefs = want ?: server ?: NotifyPrefs.DEFAULT,
            saving = busy,
            error = err,
            loadError = (stored as? DataState.Failed)?.failure?.message?.takeIf { want == null && server == null }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotifySettingsUi())

    private fun current(): NotifyPrefs = desired.value ?: state.value.prefs

    /** Any change to the global part: all Circles, categories, mentions through mutes, quiet hours, previews. */
    fun update(change: (NotifyPrefs) -> NotifyPrefs) {
        val before = current()
        val next = change(before)
        if (next == before) return
        desired.value = next
        error.value = null
        save(before) { repo.api.setNotifyPrefs(next) }
    }

    /** One circle's setting. Muting needs no confirmation; it can be undone the same way. */
    fun setCircle(circleId: String, mode: CircleNotifyMode, cats: Map<NotifyCat, Boolean>? = null) {
        val before = current()
        val base = before.forCircle(circleId)
        val nextCircle = CircleNotify(mode, cats ?: base.cats)
        val nextMap = if (mode == CircleNotifyMode.All) before.circles - circleId else before.circles + (circleId to nextCircle)
        val next = before.copy(circles = nextMap)
        if (next == before) return
        desired.value = next
        error.value = null
        save(before) { repo.api.setCircleNotify(circleId, mode, if (mode == CircleNotifyMode.Custom) nextCircle.cats else null) }
    }

    /**
     * Someone muted this circle with an older version (the mute lived only on their member document). Their choice
     * is carried into the new settings once, so every screen agrees with what the server already does.
     */
    fun adoptLegacyMute(circleId: String, legacyMuted: Boolean) {
        if (!legacyMuted || state.value.loading) return
        if (current().circles.containsKey(circleId)) return
        setCircle(circleId, CircleNotifyMode.Muted)
    }

    private fun save(before: NotifyPrefs, call: suspend () -> CirclesResult<NotifyPrefs>) {
        retry = { save(before, call) }
        viewModelScope.launch {
            mutex.withLock {
                saving.value = true
                val r = call()
                saving.value = false
                when (r) {
                    is CirclesResult.Ok -> { desired.value = r.value; error.value = null; retry = null }
                    is CirclesResult.Err -> {
                        // Back to what is stored; say what happened and offer to try again.
                        desired.value = null
                        error.value = r.failure.message.ifBlank { "Couldn't save. Check your connection." }
                    }
                }
            }
        }
    }

    fun retry() { error.value = null; retry?.invoke() }
    fun dismissError() { error.value = null }

    class Factory(private val repo: CirclesRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = NotifySettingsViewModel(repo) as T
    }
}

// ---------------------------------------------------------------------------------------------------------------
// The phone's side: permission and channels
// ---------------------------------------------------------------------------------------------------------------

/** What Android allows, read fresh each time the screen comes back to the front. */
data class PhoneNotifyStatus(
    /** Android 13+: the notification permission. Always true before Android 13. */
    val permission: Boolean,
    /** The app-wide switch in Android settings. */
    val appEnabled: Boolean,
    val channels: List<CirclesNotifier.ChannelInfo>
) {
    val canShow: Boolean get() = permission && appEnabled
    fun blocked(channelId: String): Boolean = channels.firstOrNull { it.id == channelId }?.blocked == true

    companion object {
        fun read(context: Context): PhoneNotifyStatus {
            val permission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            val app = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
            return PhoneNotifyStatus(permission, app, CirclesNotifier.channels(context))
        }
    }
}

/** Opens this app's notification page in Android settings (or one Circles channel's page). */
fun openNotificationSettings(context: Context, channelId: String? = null) {
    val intent = when {
        channelId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun rememberPhoneStatus(): State<PhoneNotifyStatus> {
    val context = LocalContext.current
    val status = remember { mutableStateOf(PhoneNotifyStatus.read(context)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        status.value = PhoneNotifyStatus.read(context)
    }
    return status
}

// ---------------------------------------------------------------------------------------------------------------
// The global screen
// ---------------------------------------------------------------------------------------------------------------

/**
 * Circles notifications, everything in one place, in the order people think about it:
 * the phone (permission and channels), all Circles, what you hear about, each circle, quiet hours, previews.
 * Opened from the Circles list and from a circle's notification sheet.
 */
@Composable
fun CirclesNotificationSettingsDialog(
    vm: NotifySettingsViewModel,
    circles: List<Circle>,
    onDismiss: () -> Unit,
    onOpenCircle: (Circle) -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MM.colors.background) {
            val state by vm.state.collectAsState()
            CirclesNotificationSettingsContent(state, circles, vm, onDismiss, onOpenCircle)
        }
    }
}

@Composable
fun CirclesNotificationSettingsContent(
    state: NotifySettingsUi,
    circles: List<Circle>,
    vm: NotifySettingsViewModel?,
    onBack: () -> Unit,
    onOpenCircle: (Circle) -> Unit = {},
    phone: PhoneNotifyStatus? = null
) {
    val context = LocalContext.current
    val livePhone by rememberPhoneStatus()
    val ph = phone ?: livePhone
    val p = state.prefs
    var circleSheet by remember { mutableStateOf<Circle?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = MM.space.s, vertical = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MM.colors.ink) }
            Text("Circles notifications", style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.weight(1f).semantics { heading() })
            if (state.saving) Text("Saving…", style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(end = MM.space.m))
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MM.space.l).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(MM.space.l)
        ) {
            state.error?.let { StatusLine(StatusKind.Error, "$it Your last change wasn't saved.", actionLabel = "Retry", onAction = { vm?.retry() }) }
            state.loadError?.let { StatusLine(StatusKind.Warning, "Your settings couldn't load: $it Changes may not save until you're back online.") }

            // 1. The phone. Nothing in the app can override these switches, so they come first and say so.
            PhoneSection(ph)

            // 2. All Circles.
            Group("All circles") {
                SwitchRow(
                    "Circles notifications",
                    if (p.enabled) "On. Choose below what reaches you." else "Off. You'll still see what's new when you open Circles.",
                    p.enabled, enabled = !state.loading
                ) { on -> vm?.update { it.copy(enabled = on) } }
                Text(
                    "Notifications reach your phone when you're away. The counts and dots in Circles always show what's new, whatever you choose here.",
                    style = MM.type.caption, color = MM.colors.inkMuted
                )
            }

            // 3. What you hear about.
            Group("What reaches you") {
                NotifyCat.entries.forEachIndexed { i, cat ->
                    if (i > 0) CirclesRowDivider(startInset = 0.dp)
                    val blocked = ph.blocked(CirclesNotifier.channelForCat(cat))
                    SwitchRow(
                        cat.label,
                        if (blocked) "${cat.detail}. Turned off in your phone's settings." else cat.detail,
                        p.isOn(cat), enabled = p.enabled && !state.loading
                    ) { on -> vm?.update { it.copy(cats = it.cats + (cat to on)) } }
                }
            }

            Group("Muted circles") {
                SwitchRow(
                    "Mentions and replies still reach me",
                    "In a muted circle, you'll still hear when someone mentions you, replies to you, or posts an announcement.",
                    p.breakThrough, enabled = p.enabled && !state.loading
                ) { on -> vm?.update { it.copy(breakThrough = on) } }
            }

            // 4. Each circle.
            if (circles.isNotEmpty()) Group("Each circle") {
                circles.forEachIndexed { i, c ->
                    if (i > 0) CirclesRowDivider(startInset = 0.dp)
                    val mode = p.forCircle(c.id).mode
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch).clickable(onClickLabel = "Change notifications for ${c.name}") { circleSheet = c }
                            .padding(vertical = MM.space.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MM.space.m)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MM.type.body, color = MM.colors.ink)
                            Text(p.circleSummary(c.id), style = MM.type.caption, color = MM.colors.inkSecondary)
                        }
                        if (mode == CircleNotifyMode.Muted) Icon(Icons.Rounded.NotificationsOff, "Muted", tint = MM.colors.inkMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 5. Quiet hours.
            Group("Quiet hours") {
                SwitchRow(
                    "Quiet hours",
                    if (p.quiet.on) "Nothing from Circles between ${QuietHours.hhmm(p.quiet.start)} and ${QuietHours.hhmm(p.quiet.end)}. Your counts still update." else "Pause Circles notifications overnight.",
                    p.quiet.on, enabled = p.enabled && !state.loading
                ) { on -> vm?.update { it.copy(quiet = it.quiet.copy(on = on, tz = java.util.TimeZone.getDefault().id)) } }
                if (p.quiet.on) Row(horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
                    TimeChip("From", p.quiet.start) { m -> vm?.update { it.copy(quiet = it.quiet.copy(start = m, tz = java.util.TimeZone.getDefault().id)) } }
                    TimeChip("Until", p.quiet.end) { m -> vm?.update { it.copy(quiet = it.quiet.copy(end = m, tz = java.util.TimeZone.getDefault().id)) } }
                }
            }

            // 6. What a notification shows.
            Group("On the lock screen") {
                SwitchRow(
                    "Hide names and words",
                    "Notifications say only \"New messages\" or \"New post\" and the circle's name.",
                    p.previewHidden, enabled = p.enabled && !state.loading
                ) { on -> vm?.update { it.copy(previewHidden = on) } }
            }
            Spacer(Modifier.height(MM.space.xl))
        }
    }
    circleSheet?.let { c ->
        CircleNotifySheet(c.name, p.forCircle(c.id), p, state.saving, onDismiss = { circleSheet = null }) { mode, cats -> vm?.setCircle(c.id, mode, cats) }
    }
}

@Composable
private fun PhoneSection(ph: PhoneNotifyStatus) {
    val context = LocalContext.current
    val store = remember { SharedPrefsPushTokenStore(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (!granted) openNotificationSettings(context) }
    Group("This phone") {
        when {
            !ph.permission -> {
                StatusLine(StatusKind.Warning, "Notifications aren't allowed on this phone, so nothing from Circles can reach you. Your counts in Circles still work.")
                TextAction("Allow notifications", {
                    // Ask once in the app; after that Android only lets people change it in settings.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !store.askedPermission) {
                        store.askedPermission = true
                        ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else openNotificationSettings(context)
                })
            }
            !ph.appEnabled -> {
                StatusLine(StatusKind.Warning, "Notifications for MeetingMind are turned off in your phone's settings.")
                TextAction("Open phone settings", { openNotificationSettings(context) })
            }
            else -> {
                Text("Notifications are allowed.", style = MM.type.body, color = MM.colors.ink)
                val off = ph.channels.filter { it.blocked }
                if (off.isNotEmpty()) {
                    Text(
                        "Turned off in your phone's settings: ${off.joinToString(", ") { it.name.lowercase() }}. Your phone's switch wins over the ones here.",
                        style = MM.type.caption, color = MM.colors.inkSecondary
                    )
                }
                TextAction("Sounds and more in phone settings", { openNotificationSettings(context) })
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------
// One circle
// ---------------------------------------------------------------------------------------------------------------

/**
 * One circle's notifications, from inside the circle: Everything, Custom (pick categories) or Muted. A change saves
 * at once, with no confirmation, and is undone the same way.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircleNotifySheet(
    circleName: String,
    current: CircleNotify,
    prefs: NotifyPrefs,
    saving: Boolean,
    onDismiss: () -> Unit,
    onOpenAll: (() -> Unit)? = null,
    error: String? = null,
    onRetry: () -> Unit = {},
    onChange: (CircleNotifyMode, Map<NotifyCat, Boolean>?) -> Unit
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MM.colors.surfaceRaised) {
        CircleNotifyBody(circleName, current, prefs, saving, onOpenAll, error, onRetry, onChange = onChange)
    }
}

@Composable
fun CircleNotifyBody(
    circleName: String,
    current: CircleNotify,
    prefs: NotifyPrefs,
    saving: Boolean,
    onOpenAll: (() -> Unit)? = null,
    error: String? = null,
    onRetry: () -> Unit = {},
    /** False when placed inside a sheet that already scrolls. */
    standalone: Boolean = true,
    onChange: (CircleNotifyMode, Map<NotifyCat, Boolean>?) -> Unit
) {
    Column(
        if (standalone) Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = MM.space.l).padding(bottom = MM.space.xl).navigationBarsPadding()
        else Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (standalone) "Notifications from $circleName" else "Notifications", style = if (standalone) MM.type.heading else MM.type.title, color = MM.colors.ink, modifier = Modifier.weight(1f).semantics { heading() })
            if (saving) Text("Saving…", style = MM.type.caption, color = MM.colors.inkMuted)
        }
        error?.let { StatusLine(StatusKind.Error, "$it Not saved.", actionLabel = "Retry", onAction = onRetry) }
        if (!prefs.enabled) StatusLine(StatusKind.Info, "Circles notifications are off for all circles. This circle's choice applies when you turn them back on.")

        val options = listOf(
            CircleNotifyMode.All to "Everything you get from Circles",
            CircleNotifyMode.Custom to "Choose what this circle sends you",
            CircleNotifyMode.Muted to if (prefs.breakThrough) "Nothing, except mentions and replies to you" else "Nothing from this circle"
        )
        Column(Modifier.fillMaxWidth()) {
            options.forEach { (mode, detail) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch)
                        .selectable(selected = current.mode == mode, role = Role.RadioButton) { onChange(mode, null) }
                        .padding(vertical = MM.space.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MM.space.m)
                ) {
                    RadioButton(selected = current.mode == mode, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = MM.colors.accent, unselectedColor = MM.colors.inkMuted))
                    Column(Modifier.weight(1f)) {
                        Text(mode.label, style = MM.type.body, color = MM.colors.ink)
                        Text(detail, style = MM.type.caption, color = MM.colors.inkSecondary)
                    }
                }
            }
        }
        if (current.mode == CircleNotifyMode.Custom) {
            MMCard(contentPadding = MM.space.m) {
                NotifyCat.entries.forEachIndexed { i, cat ->
                    if (i > 0) CirclesRowDivider(startInset = 0.dp)
                    SwitchRow(cat.label, cat.detail, current.cats[cat] == true, enabled = true) { on ->
                        onChange(CircleNotifyMode.Custom, current.cats + (cat to on))
                    }
                }
            }
        }
        Text(
            "New messages and posts still show in Circles with a count, whatever you choose.",
            style = MM.type.caption, color = MM.colors.inkMuted
        )
        if (onOpenAll != null) TextAction("All Circles notification settings", onOpenAll)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Small parts
// ---------------------------------------------------------------------------------------------------------------

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        CirclesSectionTitle(title)
        MMCard(contentPadding = MM.space.l) { Column(verticalArrangement = Arrangement.spacedBy(MM.space.s), content = content) }
    }
}

/** A row that is one switch for screen readers: the label and the state are read together. */
@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = MM.space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MM.type.body, color = if (enabled) c.ink else c.inkMuted)
            if (subtitle != null) Text(subtitle, style = MM.type.caption, color = c.inkSecondary)
        }
        Switch(
            checked = checked, onCheckedChange = null, enabled = enabled,
            colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, uncheckedThumbColor = c.surface, uncheckedTrackColor = c.track)
        )
    }
}

@Composable
private fun TimeChip(label: String, minutes: Int, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    Surface(
        onClick = {
            android.app.TimePickerDialog(context, { _, h, m -> onPick(h * 60 + m) }, minutes / 60, minutes % 60, android.text.format.DateFormat.is24HourFormat(context)).show()
        },
        shape = MM.radius.pill, color = MM.colors.surfaceSunk
    ) {
        Text("$label ${QuietHours.hhmm(minutes)}", style = MM.type.secondary, color = MM.colors.ink, modifier = Modifier.padding(horizontal = MM.space.m, vertical = MM.space.s))
    }
}
