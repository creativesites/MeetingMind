package com.craftflowtechnologies.meetingmind.core.circles2

import android.content.Context
import android.util.Log
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.craftflowtechnologies.meetingmind.core.firebase.AuthAvailability
import com.craftflowtechnologies.meetingmind.core.firebase.FirebaseAuthManager
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.concurrent.CancellationException

/** How "Keep your circles on any phone" ended. */
sealed interface LinkResult {
    /** This anonymous account is now a Google account; nothing about the circles changed. */
    data class Linked(val email: String?) : LinkResult
    /** That Google account already has its own Circles account (probably from another phone). Offer to switch to it. */
    data class AlreadyInUse(val email: String?) : LinkResult
    /** The person closed the Google picker. Nothing to say. */
    data object Cancelled : LinkResult
    /** Google sign-in can't work on this build or phone (no web client id, no Google account). One plain line. */
    data class Unavailable(val message: String) : LinkResult
    data class Failed(val message: String) : LinkResult
}

/** Who the caller is. Circles starts anonymous; "Keep your circles on any phone" links that account to Google. */
interface CirclesAuth {
    /** Signs in anonymously if needed and returns the uid. */
    suspend fun ensureSignedIn(): CirclesResult<String>
    /** A fresh ID token for the Worker. */
    suspend fun idToken(): CirclesResult<String>
    /** The uid if already signed in (no network). */
    val currentUid: String?
    /**
     * True when the account isn't tied to Google: a guest, or a guest this phone brought back (registerDevice).
     * Such an account is kept by this phone; Google sign-in keeps it on any phone.
     */
    val isAnonymous: Boolean
    /** The Google account's email when linked, else null. */
    val linkedEmail: String?
    /** Links the anonymous user to a Google account chosen in [activityContext] (an Activity). */
    suspend fun linkGoogle(activityContext: Context): LinkResult
    /** After [LinkResult.AlreadyInUse] and the person agreeing: signs in as that existing account. */
    suspend fun switchToLinkedAccount(): LinkResult
    /**
     * A fresh ID token for the current guest (anonymous) account, or null when signed in with Google. Taken just before
     * switching accounts: it is the proof the Worker needs to carry this phone's circles over to the signed-in account.
     */
    suspend fun guestToken(): String? = null
    /** Signs in as the account this phone belonged to, with the Worker's token (registerDevice). True when it worked. */
    suspend fun signInWithRestoreToken(token: String): Boolean = false
}

class FirebaseCirclesAuth(private val context: Context) : CirclesAuth {
    private val auth: FirebaseAuth? by lazy {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context)
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Auth unavailable: ${e.message}")
            null
        }
    }

    override val currentUid: String? get() = auth?.currentUser?.uid
    override val isAnonymous: Boolean get() = auth?.currentUser?.let { !it.isGoogle() } ?: true

    private fun com.google.firebase.auth.FirebaseUser.isGoogle(): Boolean =
        providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }

    /** One anonymous sign-in at a time: two screens asking at once must not create two accounts. */
    private val signInLock = kotlinx.coroutines.sync.Mutex()

    override suspend fun ensureSignedIn(): CirclesResult<String> {
        val a = auth ?: return CirclesFailure.notConnected.asResult()
        a.currentUser?.uid?.let { return CirclesResult.Ok(it) }
        return signInLock.withLock { signInAnonymouslyOnce(a) }
    }

    private suspend fun signInAnonymouslyOnce(a: FirebaseAuth): CirclesResult<String> {
        // Another caller may have finished signing in while this one waited for the lock.
        a.currentUser?.uid?.let { return CirclesResult.Ok(it) }
        return try {
            val uid = a.signInAnonymously().await().user?.uid
            if (uid != null) CirclesResult.Ok(uid) else CirclesFailure.signedOut.asResult()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The error code says why (a provider that is off, no network). The message is not logged: it can carry detail.
            val code = (e as? FirebaseAuthException)?.errorCode
            Log.w(TAG, "Anonymous sign-in failed, code=${code ?: e.javaClass.simpleName}")
            anonymousSignInFailure(code).asResult()
        }
    }

    override val linkedEmail: String? get() {
        val user = auth?.currentUser?.takeIf { it.isGoogle() } ?: return null
        return user.email ?: user.providerData.firstNotNullOfOrNull { it.email }
    }

    private val googleSignIn by lazy { FirebaseAuthManager(context) }
    /** The Google credential that collided with another account, kept only until the person decides to switch. */
    @Volatile private var collided: AuthCredential? = null

    override suspend fun linkGoogle(activityContext: Context): LinkResult {
        val a = auth ?: return LinkResult.Unavailable("Circles isn't connected yet.")
        if (googleSignIn.authAvailability is AuthAvailability.NotConfigured) {
            return LinkResult.Unavailable("Google sign-in isn't set up in this version of the app yet.")
        }
        if (ensureSignedIn() is CirclesResult.Err) return LinkResult.Failed(CirclesFailure.signedOut.message)
        val user = a.currentUser ?: return LinkResult.Failed(CirclesFailure.signedOut.message)
        if (user.isGoogle()) return LinkResult.Linked(linkedEmail)
        val idToken = googleSignIn.requestGoogleIdToken(activityContext).getOrElse { e ->
            return when (e) {
                is GetCredentialCancellationException -> LinkResult.Cancelled
                is NoCredentialException -> LinkResult.Unavailable("There's no Google account on this phone. Add one in Settings, then try again.")
                else -> LinkResult.Failed("Couldn't open Google sign-in. Try again in a moment.")
            }
        }
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        return try {
            val result = user.linkWithCredential(credential).await()
            LinkResult.Linked(result.user?.email ?: linkedEmail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthUserCollisionException) {
            collided = e.updatedCredential ?: credential
            LinkResult.AlreadyInUse(e.email)
        } catch (e: Exception) {
            Log.w(TAG, "Linking failed: ${e.message}")
            LinkResult.Failed("Couldn't link your Google account. Check your connection and try again.")
        }
    }

    override suspend fun switchToLinkedAccount(): LinkResult {
        val a = auth ?: return LinkResult.Unavailable("Circles isn't connected yet.")
        val credential = collided ?: return LinkResult.Failed("Choose your Google account again to switch.")
        return try {
            val result = a.signInWithCredential(credential).await()
            collided = null
            LinkResult.Linked(result.user?.email)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Switching account failed: ${e.message}")
            collided = null
            LinkResult.Failed("Couldn't switch accounts. Choose your Google account again.")
        }
    }

    override suspend fun guestToken(): String? {
        val user = auth?.currentUser?.takeIf { !it.isGoogle() } ?: return null
        return try {
            user.getIdToken(true).await()?.token?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun signInWithRestoreToken(token: String): Boolean {
        val a = auth ?: return false
        return try {
            signInLock.withLock { a.signInWithCustomToken(token).await().user != null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Restoring this phone's account failed, code=${(e as? FirebaseAuthException)?.errorCode ?: e.javaClass.simpleName}")
            false
        }
    }

    override suspend fun idToken(): CirclesResult<String> {
        val signedIn = ensureSignedIn()
        if (signedIn is CirclesResult.Err) return signedIn
        return try {
            val token = auth?.currentUser?.getIdToken(false)?.await()?.token
            if (token.isNullOrBlank()) CirclesFailure.signedOut.asResult() else CirclesResult.Ok(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CirclesFailure.offline.asResult()
        }
    }

    private companion object { const val TAG = "CirclesAuth" }
}
