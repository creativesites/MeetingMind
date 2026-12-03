package com.craftflowtechnologies.meetingmind.core.circles2

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reinstalling, or signing in on another phone, must never cost anyone their circles or their admin role
 * (founder, 2026-12-03; docs/CIRCLES_ACCOUNT_RECOVERY.md). The Worker side is in server/circles-api devices.test.js.
 */
class DeviceRestoreTest {
    private val phone = DeviceIds(androidId = "3f2a9c1b7d4e6a80", secret = "k".repeat(43))

    private fun repo(api: FakeApi, auth: FakeAuth, store: LocalCircleStore = InMemoryLocalCircleStore()) =
        CirclesRepository(api, FakeData(), auth, store, clock = { 1L }, device = { phone })

    @Test fun `a reinstalled guest phone signs back in as its old account before the list loads`() = runTest {
        val api = FakeApi().apply {
            deviceAnswers = mutableListOf(DeviceCheck.Restore("token-for:guest-old"), DeviceCheck.Registered)
            myCirclesResult = listOf("c1", "c2")
        }
        val auth = FakeAuth(uid = "guest-new", anonymous = true)
        val store = InMemoryLocalCircleStore()
        repo(api, auth, store).refresh()

        assertEquals("guest-old", auth.currentUid)
        assertEquals(listOf("registerDevice", "registerDevice", "myCircles"), api.calls.filter { it in setOf("registerDevice", "myCircles") })
        assertEquals(listOf("c1", "c2"), store.circleIds())
        assertEquals(listOf(phone, phone), api.deviceIds)
    }

    @Test fun `circles the new guest made before the restore come along`() = runTest {
        val api = FakeApi().apply { deviceAnswers = mutableListOf(DeviceCheck.Restore("token-for:guest-old"), DeviceCheck.Registered) }
        val auth = FakeAuth(uid = "guest-new", anonymous = true)
        repo(api, auth, InMemoryLocalCircleStore().apply { addCircle("made-meanwhile") }).checkDevice()
        assertEquals(listOf("guest:guest-new"), api.adoptTokens)
    }

    @Test fun `a phone that belonged to a Google account offers Continue as, and signs in nobody by itself`() = runTest {
        val api = FakeApi().apply { deviceAnswers = mutableListOf(DeviceCheck.Google("c•••r@gmail.com")) }
        val auth = FakeAuth(uid = "guest-new", anonymous = true)
        val r = repo(api, auth)
        r.refresh()
        assertEquals(WelcomeBack("c•••r@gmail.com"), r.welcomeBack.value)
        assertEquals("guest-new", auth.currentUid)
        assertTrue(auth.restoredWith.isEmpty())
    }

    @Test fun `checked once per launch, and tried again after a failure`() = runTest {
        val api = FakeApi()
        val r = repo(api, FakeAuth())
        api.nextFailure = CirclesFailure.offline
        r.checkDevice()
        r.checkDevice()
        r.checkDevice()
        assertEquals(2, api.deviceIds.size)
    }

    @Test fun `a refused restore token leaves the phone as it is and tries again next time`() = runTest {
        val api = FakeApi().apply { deviceAnswers = mutableListOf(DeviceCheck.Restore("token-for:guest-old")) }
        val auth = FakeAuth(uid = "guest-new", anonymous = true).apply { restoreWorks = false }
        val r = repo(api, auth)
        r.checkDevice(); r.checkDevice()
        assertEquals("guest-new", auth.currentUid)
        assertEquals(2, api.deviceIds.size)
    }

    @Test fun `switching to a Google account registers the phone to it and clears the offer`() = runTest {
        val api = FakeApi().apply { deviceAnswers = mutableListOf(DeviceCheck.Google("c•••r@gmail.com"), DeviceCheck.Registered) }
        val auth = FakeAuth(uid = "guest-new", anonymous = true)
        val r = repo(api, auth)
        r.checkDevice()
        assertTrue(r.switchAccountKeepingCircles() is LinkResult.Linked)
        assertNull(r.welcomeBack.value)
        assertEquals(2, api.deviceIds.size)
    }

    @Test fun `no device ids, no call`() = runTest {
        val api = FakeApi()
        CirclesRepository(api, FakeData(), FakeAuth(), InMemoryLocalCircleStore(), clock = { 1L }, device = { DeviceIds(null, null) }).checkDevice()
        assertTrue(api.deviceIds.isEmpty())
    }

    @Test fun `the Worker's answers parse`() {
        fun p(json: String) = DeviceCheck.parse(org.json.JSONObject(json))
        assertEquals(DeviceCheck.Restore("t"), p("""{"status":"restore","token":"t"}"""))
        assertEquals(DeviceCheck.Registered, p("""{"status":"restore"}"""))
        assertEquals(DeviceCheck.Google("a•••b@x.com"), p("""{"status":"google","emailHint":"a•••b@x.com"}"""))
        assertEquals(DeviceCheck.Google(null), p("""{"status":"google","emailHint":null}"""))
        assertEquals(DeviceCheck.Kept, p("""{"status":"kept"}"""))
        assertEquals(DeviceCheck.Registered, p("""{"status":"registered"}"""))
    }
}
