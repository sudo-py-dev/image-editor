#!/usr/bin/env bash
# Checks the tools, and builds the app once.
set -euo pipefail
cd "$(dirname "$0")/.."

java -version 2>&1 | grep -q 'version "21' || { echo "Please install JDK 21 and try again."; exit 1; }

sdk=${ANDROID_HOME:-}
if [ -z "$sdk" ]; then
  for place in "$HOME/Android/Sdk" "$HOME/Library/Android/sdk"; do
    if [ -d "$place" ]; then sdk=$place; fi
  done
fi
if [ -z "$sdk" ] && [ ! -f local.properties ]; then
  echo "The Android SDK was not found. Install Android Studio, or set ANDROID_HOME."
  exit 1
fi
[ -f local.properties ] || echo "sdk.dir=$sdk" > local.properties

./gradlew assembleDebug
echo "Ready. The app is in app/build/outputs/apk/debug/"
