#!/usr/bin/env bash
# Starts the emulator that the flows run on, and makes it the first time. Its camera shows real/label.jpg, which only the flow of the real
# app looks at. Stays in the foreground: Ctrl+C stops it. More options go to the emulator, such as -no-window.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
NAME="${AVD:-remindmed_37}"
# With Google Play services, which signing in needs.
IMAGE="system-images;android-37.2;google_apis;x86_64"

if ! "$SDK/emulator/emulator" -list-avds | grep -qx "$NAME"; then
  "$SDK/cmdline-tools/latest/bin/sdkmanager" emulator platform-tools "$IMAGE"
  echo no | "$SDK/cmdline-tools/latest/bin/avdmanager" create avd --name "$NAME" --package "$IMAGE" --device pixel_9
fi
exec "$SDK/emulator/emulator" -avd "$NAME" -no-snapshot -no-boot-anim -camera-back "imagefile:$PWD/real/label.jpg" "$@"
