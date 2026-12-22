#!/bin/sh
# Run by Xcode before it compiles the app: builds the shared Kotlin code and copies the fonts in.
set -e
fonts="$SRCROOT/../../app/src/main/res/font"
if [ -d "$SRCROOT/Prebuilt/$PLATFORM_NAME/Shared.framework" ]; then
  # The ready-made package from GitHub: the Kotlin code is already built, so no Java or Gradle is needed.
  echo "Using the ready-made shared code"
  fonts="$SRCROOT/Prebuilt/Fonts"
else
  if [ -z "$JAVA_HOME" ] && ! /usr/libexec/java_home >/dev/null 2>&1; then
    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
  fi
  cd "$SRCROOT/.."
  ./gradlew :shared:embedAndSignAppleFrameworkForXcode
fi
mkdir -p "$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH"
cp "$fonts"/*.ttf "$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH/"
