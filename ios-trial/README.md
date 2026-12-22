# MeetingMind iPhone trial

A small iPhone app that tests the plan for the iPhone version of MeetingMind before the real work starts.
It is separate from the Android app: nothing in `../app` is changed, and nothing here ships.

**The trial passes when**, on a real iPhone:
1. a 60-minute recording with the screen locked is complete,
2. it comes back as a transcript through MeetingMind's own service,
3. the home screen, with its moving garden, scrolls smoothly.

## Put it on your iPhone (free Apple account)

To build it on your own Mac with a coding agent, start with `BUILD_ON_MAC.md`. The ready-made download below exists only
once the GitHub workflow has had a green run.

1. On GitHub, open **Actions**, **iPhone trial**, the latest green run, and download **MeetingMindTrial-for-Xcode**. Unzip it.
2. Open `MeetingMindTrial.xcodeproj` in Xcode 26.
3. In Xcode, **Settings**, **Accounts**, add your Apple account if it isn't there.
4. Click **MeetingMindTrial** at the top of the left column, then **Signing & Capabilities**, and choose your name under **Team**.
   If Xcode says the bundle identifier is taken, add a few letters to the end of it.
5. Connect the iPhone with a cable, unlock it, and tap **Trust**.
   On the iPhone, turn on **Settings, Privacy & Security, Developer Mode**. It restarts once.
6. Pick your iPhone at the top of the Xcode window and press **Run**.
7. The first time, the iPhone refuses to open it. Go to **Settings, General, VPN & Device Management**, tap your account and **Trust**.

With a free account the app stops opening after 7 days. Press **Run** again to renew it; recordings stay.

## Do the hour test

1. Scroll to **Your plan** and paste your RevenueCat ID, or the service stops at 30 minutes a month.
   In the Android app it is under Plans, Redeem a code, "Code not working?".
2. Start a recording, lock the phone and leave it for an hour. Take a phone call during it if you can.
3. Stop it, check the length, tap **Transcribe** and keep the app open until the transcript is ready.

## How it is put together

- `shared/reused-files.txt` lists the Android files that are compiled for iPhone, straight from `../app`. They are
  copied at build time; only imports are added. The database's list of tables and queries is taken from `MeetMindDatabase.kt`.
- `shared/src/commonMain/kotlin/shims`: small stand-ins for the Java classes those files use (`org.json`, `java.io.File`, `UUID`).
- `shared/src/commonMain/kotlin/swapped`: iPhone versions of Android files that touch Android itself.
- `shared/src/commonMain/kotlin/app`: the trial's own code and screens.
- `iosApp`: the Xcode project. `PhoneRecorder.swift` is the recorder; everything on screen is shared Kotlin.

To build it from source on a Mac, open `iosApp/MeetingMindTrial.xcodeproj` and press Run. It needs Java 17 or newer
(Android Studio's own is found by itself), and the first build downloads a few GB and takes several minutes.

On any computer: `./gradlew :shared:compileKotlinIosArm64`. On a Mac: `./gradlew :shared:iosSimulatorArm64Test`.
`.github/workflows/ios-trial.yml` runs the tests, opens the app in a simulator, checks the recorder in the background and
after a kill, and packs the project.
