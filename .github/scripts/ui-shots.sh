#!/usr/bin/env bash
set +e
mkdir -p out
adb install -r app/build/outputs/apk/debug/app-debug.apk > out/install-app.txt 2>&1
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk > out/install-test.txt 2>&1
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 3
adb shell am instrument -w com.niro.antivirus.test/androidx.test.runner.AndroidJUnitRunner > out/instrument.txt 2>&1
adb shell wm size > out/wm-size.txt
adb shell wm density >> out/wm-size.txt
adb pull /sdcard/Android/data/com.niro.antivirus/files/. out/ > out/pull.txt 2>&1
cat out/instrument.txt | tail -20
grep -q "OK (" out/instrument.txt
