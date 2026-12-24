package com.craftflowtechnologies.meetingmind.core.work

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import kotlinx.coroutines.flow.first

/**
 * Whether Zuri can read and answer in Work right now, and why not when it can't. Every Work page asks here, so they all
 * give the same reason (C13).
 */
enum class WorkAiStatus(val line: String?) {
    READY(null),
    ON_DEVICE_MODE("Zuri is off here because you chose on-device mode. Turn on Internet mode in Settings, AI Engine."),
    NO_INTERNET("Zuri is waiting: this phone is offline. Your notes are saved and will be read when you are back online."),
    NOT_CONNECTED("Zuri is off because the app is not connected to its AI service. Sign in, or check Settings, AI Engine.");

    companion object {
        /** The reason, from the three things that decide it. The person's own choice is said first. */
        fun of(onDeviceMode: Boolean, online: Boolean, connected: Boolean): WorkAiStatus = when {
            onDeviceMode -> ON_DEVICE_MODE
            !online -> NO_INTERNET
            !connected -> NOT_CONNECTED
            else -> READY
        }

        suspend fun now(context: Context): WorkAiStatus {
            val profile = UserPreferencesManager(context).preferencesFlow.first().processingProfile
            val connected = runCatching { CloudAi.transport(context).refreshConfigured() }.getOrDefault(false)
            return of(profile == ProcessingProfile.OFFLINE, online(context), connected)
        }

        private fun online(context: Context): Boolean = runCatching {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }.getOrDefault(true)
    }
}
