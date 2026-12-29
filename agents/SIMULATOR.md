# Testing in the simulator (apksim)

Any agent on an x86_64 Linux container can run the app, tap through it and look at it, with no
emulator, phone or `/dev/kvm`. It uses Google's experimental `apksim`, so expect it to change.

## Set up the environment (once per container)
You need: x86_64 Linux, a JDK 17 or newer, `curl`, `unzip`, apt, and about 5 GB of disk. The network
must reach `dl.google.com`, `services.gradle.org` and Google's Maven hosts.
```sh
tools/sim/env.sh     # Android SDK (accepts its licences), local.properties, a Maven Central mirror
tools/sim/sim.sh setup   # graphics libraries and the Android CLI
```
The SDK goes to `/opt/android-sdk`; set `ANDROID_HOME` first to put it elsewhere. The first Gradle
build downloads a lot and can take 10 minutes or more, so run it in the background if your shell
limits how long a command may run. A download refused by the network is a container setting for the
founder to change, not something to work around.

## Use it
```sh
tools/sim/sim.sh build          # x86_64 debug APK
tools/sim/sim.sh start --fresh  # --fresh wipes the app's data; leave it off to keep it
tools/sim/sim.sh onboard        # a fresh install: walk to Home (about 3 minutes)
tools/sim/sim.sh shot /path/in/your/scratchpad/home.png   # then look at the image
tools/sim/sim.sh tap 868 2304   # also: swipe, text, key BACK
tools/sim/sim.sh stop
```
- Coordinates are screen pixels on a 1080 x 2400 phone.
- Look at a screenshot after every step. A tap that misses or lands early says nothing.
- `key BACK` on a screen with nothing to go back to closes the app. `log` shows why it exited.
- Useful places from Home: Personal (868, 2304). Inside Personal: Home (105, 2298), Journal
  (405, 2298), Seeds (981, 2298), the map (100, 100). Work (376, 2304).
- The app has no network in the simulator, so live AI cannot be tested there, even when built with
  `GEMINI_PROXY_URL`. Calls fail with a socket error. Test AI in unit tests or on a phone.

## What it can and cannot show
| Can | Cannot |
|---|---|
| Layout, text, navigation, forms | Speed, battery, smoothness (drawn without a GPU) |
| The 3D worlds, and tapping or dragging in them | Edge quality in 3D (no anti-aliasing here) |
| Crashes, and the app's log | Microphone, camera, sensors |
| | Google Play services: sign-in, billing, push |
| | The Learning island (a WebView with no WebGL) |

Checked on 2026-12-28, on `claude/affectionate-knuth-mumo09`: onboarding, Home, the Personal garden,
map, journal and seed jar, and the Work scenes. Faith and Circles have not been looked at. `main` has
no 3D worlds yet, and the `onboard` and tap positions may differ there.

A simulator pass is not a phone check. Say which one you did.

## The 3D worlds
The worlds need `feature/world/android/SimulatorMirror.kt`. If your branch has `feature/world` but not
that file, merge `origin/claude/affectionate-knuth-mumo09`, or the worlds stay black.

apksim never shows frames that the app's own OpenGL swaps into a `TextureView`. Under it only
(`ro.hardware=droidsim`, debug builds), `SimulatorMirror` draws each world off screen and paints it
onto the view with a Canvas. A new GL view elsewhere in the app needs the same, or it stays black.
