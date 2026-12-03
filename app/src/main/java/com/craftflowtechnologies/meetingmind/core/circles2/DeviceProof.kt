package com.craftflowtechnologies.meetingmind.core.circles2

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import android.util.Base64
import android.util.Log
import com.google.android.gms.auth.blockstore.Blockstore
import com.google.android.gms.auth.blockstore.RetrieveBytesRequest
import com.google.android.gms.auth.blockstore.StoreBytesData
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.security.SecureRandom
import java.util.concurrent.CancellationException

/**
 * What this phone shows the Worker so a reinstall (or a new phone) comes back to the same Circles account
 * (docs/CIRCLES_ACCOUNT_RECOVERY.md). Neither value is a person's data; the Worker keeps only keyed hashes of them.
 */
data class DeviceIds(
    /** Settings.Secure.ANDROID_ID: per phone, app signing key and user. Survives reinstall; reset by a factory reset. */
    val androidId: String?,
    /** 32 random bytes in Block Store: survives reinstall, and comes to a new phone with Google backup. */
    val secret: String?
) {
    val isEmpty: Boolean get() = androidId.isNullOrBlank() && secret.isNullOrBlank()
}

fun interface DeviceProof {
    /** Never throws; returns what it could read (or make). */
    suspend fun read(): DeviceIds
}

class AndroidDeviceProof(private val context: Context) : DeviceProof {
    override suspend fun read(): DeviceIds = DeviceIds(androidId(), secret())

    @SuppressLint("HardwareIds") // The purpose: the same phone finds its own account again. Hashed by the Worker.
    private fun androidId(): String? = try {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.lowercase()?.takeIf { it.matches(Regex("[0-9a-f]{8,64}")) && it != BROKEN_ANDROID_ID }
    } catch (e: Exception) {
        null
    }

    /** Reads the key from Block Store, making and saving one the first time. Null without Play services. */
    private suspend fun secret(): String? = try {
        withTimeoutOrNull(5_000) {
            val client = Blockstore.getClient(context)
            val stored = client.retrieveBytes(RetrieveBytesRequest.Builder().setKeys(listOf(KEY)).build()).await()
                .blockstoreDataMap[KEY]?.bytes
            val bytes = stored?.takeIf { it.size == SIZE } ?: ByteArray(SIZE).also { fresh ->
                SecureRandom().nextBytes(fresh)
                client.storeBytes(StoreBytesData.Builder().setKey(KEY).setBytes(fresh).setShouldBackupToCloud(true).build()).await()
            }
            Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Block Store unavailable: ${e.javaClass.simpleName}")
        null
    }

    private companion object {
        const val TAG = "DeviceProof"
        const val KEY = "mm_circles_device_key"
        const val SIZE = 32
        /** The ANDROID_ID some old emulators and Android 2.2 phones share; useless as an identity. */
        const val BROKEN_ANDROID_ID = "9774d56d682e549c"
    }
}

/** The Worker's answer to registerDevice. */
sealed interface DeviceCheck {
    /** This phone now belongs to the signed-in account (or nothing earlier needed protecting). */
    data object Registered : DeviceCheck
    /** This phone last belonged to a guest account that still has circles: sign back in as it with [token]. */
    data class Restore(val token: String) : DeviceCheck
    /** This phone last belonged to a Google account with circles: offer "Continue as [emailHint]". */
    data class Google(val emailHint: String?) : DeviceCheck
    /** A Google account signed in on a phone whose guest still has circles: the guest stays recoverable. */
    data object Kept : DeviceCheck

    companion object {
        fun parse(o: org.json.JSONObject): DeviceCheck = when (o.optString("status")) {
            "restore" -> o.optString("token").takeIf { it.isNotBlank() }?.let { Restore(it) } ?: Registered
            "google" -> Google(o.optString("emailHint").takeIf { it.isNotBlank() && it != "null" })
            "kept" -> Kept
            else -> Registered
        }
    }
}
