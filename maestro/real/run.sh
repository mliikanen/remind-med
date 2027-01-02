#!/usr/bin/env bash
# After the flow: Google's own window is open. What it says depends on the emulator's accounts, so this looks at whose it is.
cd "$(dirname "$0")"; source ../device.sh
googles_window() { adb shell dumpsys window | grep mCurrentFocus | grep -q 'com.google.android.gms/'; }
within 15 googles_window || fail "Google's sign-in didn't open"
ok "the shrunk real app opens Google's sign-in"
adb shell pm clear com.mikonoma.remindmed.debug >/dev/null
