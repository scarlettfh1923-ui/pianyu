#!/usr/bin/env bash
set -euo pipefail
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.pianyu.notes.test/com.pianyu.notes.SmokeInstrumentation | tee /tmp/pianyu-android-smoke.txt
grep -q 'PIANYU_SMOKE_PASS' /tmp/pianyu-android-smoke.txt
