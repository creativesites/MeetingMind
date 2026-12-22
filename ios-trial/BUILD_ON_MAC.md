# Build the iPhone trial on a Mac: instructions for a coding agent

Read `AGENTS.md` and `ios-trial/README.md` first. Then get this app building, checked in a simulator, and running
on the founder's own iPhone.

**Where it stands.** The shared Kotlin compiles for iPhone and its 19 tests pass in a Linux JVM copy. The Swift code,
the Xcode project file, linking, the simulator and a real iPhone have never been tried. Expect to fix some things there.

**Rules**
- Work only in `ios-trial/`, on branch `claude/project-thread-nzq517`. Never edit `app/`: its files are compiled from where they are.
- Don't open a pull request. Don't weaken or skip a test to make it pass.
- Never commit an Apple team ID, a signing file, a RevenueCat ID or any key. The repository is public.
- Don't use the live AI service for automatic checks. It spends the founder's allowance.

## 1. Check the Mac
```
xcodebuild -version                      # Xcode 26
xcrun simctl list devices available      # needs an iPhone on iOS 26
java -version                            # 17 or newer
```
No Java: `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.
No simulator: `xcodebuild -downloadPlatform iOS`. Keep about 20 GB free, and close Android Studio if the Mac has 8 GB of memory.

## 2. Run the shared tests
```
cd ios-trial
./gradlew :shared:iosSimulatorArm64Test --console=plain
```
The first run downloads a few GB. All 19 tests should pass. (On an Intel Mac this target doesn't exist: stop and say so.)

## 3. Build and open it in a simulator
Replace `iPhone 17` with a simulator from the list if needed.
```
PHONE=$(xcrun simctl list devices available | grep "iPhone 17 (" | tail -1 | grep -oE "[0-9A-F-]{36}")
xcrun simctl boot "$PHONE"; open -a Simulator
xcodebuild -project iosApp/MeetingMindTrial.xcodeproj -scheme MeetingMindTrial -configuration Debug \
  -destination "id=$PHONE" -derivedDataPath build/xcode build
APP=com.craftflowtechnologies.meetingmind.trial
xcrun simctl install "$PHONE" build/xcode/Build/Products/Debug-iphonesimulator/MeetingMindTrial.app
xcrun simctl privacy "$PHONE" grant microphone $APP
xcrun simctl launch "$PHONE" $APP
```
Look at it: the garden should move, and the fonts should be Inter and Outfit, not Apple's.
For the transcript screen: `SIMCTL_CHILD_TRIAL_SAMPLE=1 xcrun simctl launch --terminate-running-process "$PHONE" $APP`.

## 4. Check the recorder
```
mkdir -p build/screenshots
./check-recorder.sh "$PHONE"
```
It records with another app in front, then kills the app mid-recording and checks that the sound survived. If macOS asks to
let the Simulator use the microphone, the founder must allow it.

## 5. Put it on the iPhone (the founder does this part)
Ask the founder to follow steps 3 to 7 under "Put it on your iPhone" in `README.md`, opening
`ios-trial/iosApp/MeetingMindTrial.xcodeproj`. Run uses a Release build on purpose, so scrolling is judged fairly. It takes
several minutes the first time.

Choosing a team writes the team ID into `project.pbxproj`. Leave that change out of every commit.

## 6. Save and report
Commit fixes with one short message each, fetch, then push to the same branch without forcing. Report:
- which steps passed, with the output of anything that failed
- what you changed and why
- screenshots of the garden, a recording and the transcript
- anything you could not check

The trial itself passes only on a real iPhone: an hour recorded with the screen locked, its transcript, and smooth scrolling.
