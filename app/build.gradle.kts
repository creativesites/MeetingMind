import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.google.services)
}

// Build configuration values, in one place, so every build kind reads the same sources in the
// same order: the environment (CI), then local.properties (a developer's machine), then a default.
// local.properties is gitignored; this repository is public, so nothing secret is ever committed.
val localBuildProperties = Properties().apply {
  val local = rootProject.file("local.properties")
  if (local.exists()) local.inputStream().use { load(it) }
}

fun buildValue(env: String, vararg propertyNames: String, default: String = ""): String =
  System.getenv(env)?.trim()?.takeIf { it.isNotEmpty() }
    ?: propertyNames.firstNotNullOfOrNull { localBuildProperties.getProperty(it)?.trim()?.takeIf(String::isNotEmpty) }
    ?: default

// RevenueCat public SDK keys. Public by design (they ship in the app), but still chosen per build:
// a "test_" key from the RevenueCat Test Store can only be used by debug builds, and a real Play
// key is only injected into a release build.
val debugRevenueCatKey = buildValue("REVENUECAT_API_KEY_DEBUG", "revenuecat.testApiKey")
val releaseRevenueCatKey = buildValue("REVENUECAT_API_KEY", "revenuecat.apiKey")
// The managed Gemini proxy (server/gemini-proxy). Release builds route managed AI here and carry
// no raw Google key (founder decision 2026-10-25, amending B1).
val geminiProxyUrl = buildValue("GEMINI_PROXY_URL", "gemini.proxyUrl")
// The raw key is for debug builds only: a first recording works without setup while developing.
val debugSystemGeminiKey = buildValue("SYSTEM_GEMINI_API_KEY", "system.geminiApiKey", "gemini.apiKey")
// Store-required links on the paywall (Google Play needs them for subscriptions). Shown only when set.
val privacyPolicyUrl = buildValue("PRIVACY_POLICY_URL", "legal.privacyPolicyUrl")
val termsOfUseUrl = buildValue("TERMS_OF_USE_URL", "legal.termsOfUseUrl")
val circlesApiUrl = buildValue("CIRCLES_API_URL", "circles.apiUrl", default = "https://meetingmind-circles.meetingmind.workers.dev")

android {
  namespace = "com.craftflowtechnologies.meetingmind"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.craftflowtechnologies.meetingmind"
    minSdk = 24
    targetSdk = 36
    versionCode = 64
    versionName = "1.0-v64"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // Circles (docs/mvp/FAITH_V2.md section 7): base URL of the deployed Worker in server/circles-api, e.g.
    // https://circles-api.<account>.workers.dev. From local.properties (circles.apiUrl=...) or the
    // CIRCLES_API_URL environment variable, else the deployed production Worker (not a secret: every call is
    // authenticated with the user's Firebase ID token). An empty override shows "Circles isn't connected yet".
    buildConfigField("String", "CIRCLES_API_URL", "\"${circlesApiUrl.trim().replace("\"", "")}\"")
    // No built-in Gemini key in defaultConfig: debug opts in below, release never carries one.
    buildConfigField("String", "SYSTEM_GEMINI_API_KEY", "\"\"")
    // DeepSeek, the fallback for AI text. The key stays out of public builds: production goes
    // through the proxy in server/deepseek-proxy (DEEPSEEK_PROXY_URL), which holds the key and
    // enforces each install's monthly allowance. SYSTEM_DEEPSEEK_API_KEY is for private builds only.
    buildConfigField("String", "DEEPSEEK_PROXY_URL", "\"${(System.getenv("DEEPSEEK_PROXY_URL") ?: "").replace("\"", "")}\"")
    buildConfigField("String", "SYSTEM_DEEPSEEK_API_KEY", "\"${(System.getenv("SYSTEM_DEEPSEEK_API_KEY") ?: "").replace("\"", "")}\"")
    buildConfigField("Boolean", "SYSTEM_GEMINI_MODE", "true")
    // Read to Me's plan-tier gate (see GeminiKeyTierPolicy). Off for dev and test builds, which carry the
    // built-in key for everyone. Turn on only for Play Store builds: -PREAD_TO_ME_TIER_GATE=true or the env var.
    val readToMeTierGate = (findProperty("READ_TO_ME_TIER_GATE") ?: System.getenv("READ_TO_ME_TIER_GATE") ?: "false").toString().toBoolean()
    buildConfigField("Boolean", "READ_TO_ME_TIER_GATE", "$readToMeTierGate")

    // Integrations (W13): Gmail and Outlook are off by default per brief
    val emailIntegrationsEnabled = (System.getenv("FEATURE_INTEGRATIONS_EMAIL") ?: "false").toBoolean()
    buildConfigField("Boolean", "FEATURE_INTEGRATIONS_EMAIL", "$emailIntegrationsEnabled")

    // MVP (S-5): unfinished Work features stay hidden at the UI entry point until they earn their place.
    // The code stays in the tree; these flags only control what is shown. Default off.
    val recipesEnabled = (System.getenv("FEATURE_RECIPES") ?: "false").toBoolean()
    buildConfigField("Boolean", "FEATURE_RECIPES", "$recipesEnabled")
    val projectViewsEnabled = (System.getenv("FEATURE_PROJECT_VIEWS") ?: "false").toBoolean()
    buildConfigField("Boolean", "FEATURE_PROJECT_VIEWS", "$projectViewsEnabled")
    val savedViewsEnabled = (System.getenv("FEATURE_SAVED_VIEWS") ?: "false").toBoolean()
    buildConfigField("Boolean", "FEATURE_SAVED_VIEWS", "$savedViewsEnabled")
    val stubIntegrationsEnabled = (System.getenv("FEATURE_STUB_INTEGRATIONS") ?: "false").toBoolean()
    buildConfigField("Boolean", "FEATURE_STUB_INTEGRATIONS", "$stubIntegrationsEnabled")

    // The companion roster (docs/mvp/ZURI_EXPERIENCE.md §10.7): which forms are offered, in display
    // order. The founder's switch; all four forms at launch.
    buildConfigField("String", "COMPANION_FORMS", "\"ZURI,NAS,WREN,PAGE\"")
    // RevenueCat public SDK key (Play). Per build type below: debug may use a Test Store key, release
    // must use the real one, injected by CI. Empty = billing off, and the app says so honestly.
    buildConfigField("String", "REVENUECAT_API_KEY", "\"\"")
    // Base URL of server/gemini-proxy (MeetingMind-managed cloud AI). Empty = no managed AI.
    buildConfigField("String", "GEMINI_PROXY_URL", "\"${geminiProxyUrl.replace("\"", "")}\"")
    buildConfigField("String", "PRIVACY_POLICY_URL", "\"${privacyPolicyUrl.replace("\"", "")}\"")
    buildConfigField("String", "TERMS_OF_USE_URL", "\"${termsOfUseUrl.replace("\"", "")}\"")
  }

  signingConfigs {
    // One fixed key for development builds, committed on purpose: it only signs the separate
    // "MeetingMind Dev" app (.dev), and a fixed key means each new dev APK updates the last one
    // in place — keeping its notes — instead of every build machine minting its own.
    getByName("debug") {
      storeFile = file("dev-debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
    create("release") {
      // Secrets come from the environment only: this repository is public.
      storeFile = file(System.getenv("KEYSTORE_PATH") ?: "${rootDir}/meetingmind-upload-key.jks")
      storePassword = System.getenv("KEYSTORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
  }

  buildTypes {
    debug {
      // Installs beside the tester/Play app, never over it: its own package, name and data.
      applicationIdSuffix = ".dev"
      versionNameSuffix = "-dev"
      // Live whisper (Z-25) is an experiment: testable in dev builds only.
      buildConfigField("Boolean", "COMPANION_LIVE_WHISPER", "true")
      // Sign-in registrations for W13 (docs/INTEGRATION_CREDENTIALS.md)
      buildConfigField("String", "GOOGLE_CLIENT_ID", "\"785434731634-p56sa9uf14ivlnfh2hubtn1j6nrhta7u.apps.googleusercontent.com\"")
      buildConfigField("String", "MICROSOFT_CLIENT_ID", "\"658f22a9-30c8-40e6-8400-992ace977d57\"")
      buildConfigField("String", "MICROSOFT_REDIRECT_URI", "\"msauth://com.craftflowtechnologies.meetingmind.dev/5wWRPGuPtxCEmMlzxlXOVAoSszg%3D\"")
      // Debug only: a RevenueCat Test Store key (never a real Play key) and the raw Gemini key, so a
      // fresh development install can record and reach a paywall without any setup.
      buildConfigField("String", "REVENUECAT_API_KEY", "\"${debugRevenueCatKey.replace("\"", "")}\"")
      buildConfigField("String", "SYSTEM_GEMINI_API_KEY", "\"${debugSystemGeminiKey.replace("\"", "")}\"")      // Debug builds keep their own tier switch in Settings (TieringModeStore).
      buildConfigField("Boolean", "CLOSED_TESTING_ALL_ACCESS", "false")
    }
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
      buildConfigField("Boolean", "COMPANION_LIVE_WHISPER", "false")
      // The Play build sells plans with the real (goog_) key, injected by CI. RevenueCat refuses a
      // test_ key in a release build, so a Test Store key can never leak into a Play artifact.
      buildConfigField("String", "REVENUECAT_API_KEY", "\"${releaseRevenueCatKey.replace("\"", "")}\"")
      // Founder decision 2026-10-25 (amends B1): a Play build carries NO raw Google key. Managed AI
      // goes through the proxy, which holds the key and meters each plan's allowance.
      buildConfigField("String", "SYSTEM_GEMINI_API_KEY", "\"\"")
      // Closed testing (founder decision 2026-11-17): tiers are off and every tester has everything,
      // as if on Pro lifetime. Set meetingmind.closedTestingAllAccess=false in gradle.properties
      // for the production launch (see agents/PLAY_STORE.md).
      buildConfigField(
        "Boolean", "CLOSED_TESTING_ALL_ACCESS",
        (providers.gradleProperty("meetingmind.closedTestingAllAccess").orNull ?: "false").toBoolean().toString()
      )
      // Sign-in registrations for W13 (docs/INTEGRATION_CREDENTIALS.md)
      buildConfigField("String", "GOOGLE_CLIENT_ID", "\"785434731634-k9t9e8c1altm4boq43j5f5t4p06ksdhk.apps.googleusercontent.com\"")
      buildConfigField("String", "MICROSOFT_CLIENT_ID", "\"658f22a9-30c8-40e6-8400-992ace977d57\"")
      buildConfigField("String", "MICROSOFT_REDIRECT_URI", "\"msauth://com.craftflowtechnologies.meetingmind/FESXSvN0NJAEHo4M4ZnxNON6Mz0%3D\"")
    }
    // debug build type intentionally left unconfigured here so AGP falls back to its
    // built-in default debug signing config (auto-generated ~/.android/debug.keystore),
    // matching standard Android tooling behavior and requiring no manual setup step.
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  /**
   * arm64-v8a and armeabi-v7a split APKs.
   *
   * The sherpa-onnx and MediaPipe native libraries dominate this app's size, and a universal APK
   * ships every architecture's copy to every device — a quarter of a gigabyte, of which any given
   * phone uses about a third. Building one ABI takes that to ~86MB for arm64, ~60MB for armv7.
   *
   * arm64-v8a is the primary target: it is what the Galaxy S20 family runs (Exynos 990 and
   * Snapdragon 865 are both 64-bit ARM), and what every Android phone shipped in roughly the last
   * decade runs.
   * 32-bit armeabi-v7a is also built for legacy devices from 2015–2017 that are still in use.
   * The models run on 32-bit but with reduced capability; the LLM falls back to smaller models.
   *
   * Consequence worth knowing: there is no x86_64 output, so this will not install on an x86
   * emulator. An arm64 emulator (the default on Apple Silicon) is fine. Add "x86_64" to the
   * include list if an x86 emulator is needed.
   */
  // Off when building an app bundle: Play splits a bundle by ABI itself, and AGP now refuses a bundle
  // while ABI splits are on ("Multiple shrunk-resources files found", issuetracker 402800800).
  val buildingBundle = gradle.startParameter.taskNames.any { it.contains("bundle", ignoreCase = true) }
  splits {
    abi {
      isEnable = !buildingBundle
      reset()
      // -Pmeetingmind.sim=true builds for apksim on an x86_64 computer (agents/SIMULATOR.md).
      if (providers.gradleProperty("meetingmind.sim").orNull == "true") include("x86_64") else include("arm64-v8a", "armeabi-v7a")
      isUniversalApk = false
    }
  }

  // Robolectric sandboxes and screenshot bitmaps outgrow Gradle's default 512 MB test heap, which shows up as UI tests waiting forever.
  testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxHeapSize = "3g"; it.jvmArgs("-Dfile.encoding=UTF-8") } } }
  // Room's exported schemas, one JSON per database version, so migrations are tested against the
  // real shape of every version (MigrationTestHelper reads them from test assets).
  sourceSets.getByName("test").assets.srcDir("$projectDir/schemas")
  // Prompts are versioned assets (assets/prompts); also on the classpath so the pure engines
  // and their unit tests read the very same files.
  sourceSets.getByName("main").resources.srcDir("src/main/assets/prompts")
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// A Play artifact must be able to sell a plan and must reach the metered AI service. Both values
// come from CI secrets; a release built without them would ship an app that is free by accident and
// whose cloud AI has no allowance behind it. Failing the bundle is the honest outcome.
val missingForPlayBundle = buildList {
  if (releaseRevenueCatKey.isBlank() || releaseRevenueCatKey.startsWith("test_")) add("REVENUECAT_API_KEY (production goog_ key)")
  if (geminiProxyUrl.isBlank()) add("GEMINI_PROXY_URL")
  if (privacyPolicyUrl.isBlank()) add("PRIVACY_POLICY_URL")
  if (termsOfUseUrl.isBlank()) add("TERMS_OF_USE_URL")
  if (circlesApiUrl.isBlank()) add("CIRCLES_API_URL")
}
if (missingForPlayBundle.isNotEmpty()) {
  tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
    doFirst {
      throw GradleException(
        "This release build is missing ${missingForPlayBundle.joinToString(" and ")}. " +
          "Set them as environment variables (CI secrets) or in local.properties, then build again. " +
          "Without a store key the app cannot sell a plan; without the proxy its cloud AI is unmetered."
      )
    }
  }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // Subscriptions over Google Play Billing; every call into it is in core/billing/RevenueCatBillingGateway.kt.
  implementation(libs.revenuecat.purchases)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  // Optional App Lock (docs/APP_LOCK.md): the platform BiometricPrompt, so MeetingMind only ever
  // asks Android "is this the owner?" and never handles biometric data itself.
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.messaging)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  // Block Store: the Circles device key that survives reinstall (docs/CIRCLES_ACCOUNT_RECOVERY.md).
  implementation(libs.play.services.blockstore)
  implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.play.services.location)
  // Document scanner for the Work Inbox: runs on the device, and hands back a PDF or pictures (docs/PLAN_PROFESSIONAL.md D7).
  implementation(libs.mlkit.document.scanner)
  // R4 document reading (core/documents): PdfBox-Android reads the PDF text layer with positions; ML Kit
  // text recognition is unbundled, so Play services delivers its model and the APK does not grow.
  implementation(libs.pdfbox.android)
  implementation(libs.play.services.mlkit.text.recognition)
  // sherpa-onnx: on-device speech recognition (VAD + Parakeet TDT ASR). Prebuilt AAR from
  // GitHub Releases — see settings.gradle.kts ivy repository and docs/AI_ARCHITECTURE.md.
  // Declared with an explicit "@aar" artifact type since the ivy repo pattern resolves a
  // release-asset file, not a Maven/Ivy module with its own descriptor.
  implementation("k2-fsa:sherpa-onnx:${libs.versions.sherpaOnnx.get()}@aar")
  // Used only for streaming the (optional, user-initiated) local AI model download over
  // HTTPS with progress/cancellation/resume — never for any AI inference call. See
  // docs/AI_ARCHITECTURE.md privacy notes.
  implementation(libs.okhttp)
  // The speaker-segmentation model (pyannote segmentation-3.0) is distributed upstream only as
  // a .tar.bz2 release asset — this extracts the one .onnx file we need from it after download.
  // Never used for anything else (no APK asset bundling, no other archive formats).
  implementation(libs.commons.compress)
  // On-device LLM runtime for local Meeting Intelligence (see docs/AI_ARCHITECTURE.md). Runs a
  // downloaded-on-demand .task model fully offline; never makes a network call itself.
  implementation(libs.mediapipe.tasks.genai)
  // Second on-device LLM runtime, for `.litertlm` models (Gemma 4). Fully offline. Ships 64-bit
  // native code only; on armeabi-v7a the LiteRT-LM models are simply unavailable.
  implementation(libs.litertlm.android)
  // Global playback architecture: a single MediaSessionService-backed player, exposing standard
  // Android media controls (notification/lock-screen/Bluetooth). See docs/ARCHITECTURE.md.
  implementation(libs.androidx.media3.session)
  implementation(libs.androidx.media3.exoplayer)
  // Background AI processing survives app minimization/backgrounding — see MeetingProcessingWorker.
  implementation(libs.androidx.work.runtime.ktx)
  // Real word-level diffing for the AI-tools result review screen (recording page redesign
  // phase 6) — per docs/recording-page-implementation.md §4, a real diff library, not a
  // hand-rolled one.
  implementation(libs.java.diff.utils)
  // Rive: the renderer for the living companion (docs/mvp/ZURI_RIVE_BRIEF.md). The app uses only
  // its View-based RiveAnimationView, not its Compose API, so Rive's Compose BOM, Compose and
  // lifecycle-compose dependencies are excluded: left in, they would move the whole app from
  // Compose 1.7 to 1.9 and lifecycle 2.8 to 2.9. The app's own versions satisfy the View path.
  // APK cost per ABI: see docs/mvp/ZURI_RIVE_BRIEF.md §11.
  implementation(libs.rive.android) {
    exclude(group = "androidx.compose")
    exclude(group = "androidx.compose.runtime")
    exclude(group = "androidx.compose.ui")
    exclude(group = "androidx.lifecycle")
  }
  testImplementation(libs.androidx.work.testing)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  // Real org.json for JVM unit tests; the Android stub throws "not mocked".
  testImplementation("org.json:json:20240303")
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.androidx.room.testing)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
}

// Dev (debug) APKs are side-loaded from GitHub, which caps a file at 100 MiB. Compressing the native
// libraries (about 58 MB uncompressed: MediaPipe, ONNX Runtime, sherpa-onnx) keeps them well under
// it. Release bundles keep them uncompressed so Play can serve them page-aligned and mmap them.
androidComponents {
  onVariants(selector().withBuildType("debug")) { variant ->
    variant.packaging.jniLibs.useLegacyPackaging.set(true)
  }
}
