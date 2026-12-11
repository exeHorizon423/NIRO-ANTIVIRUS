#!/usr/bin/env bash
# Launch smoke test executed inside the Android emulator. Every check really runs; results go to out/.
set +e
mkdir -p out
APK=$(ls app/build/outputs/apk/debug/*.apk | head -n 1)
PKG=com.niro.antivirus
echo "api=$(adb shell getprop ro.build.version.sdk | tr -d '\r')" > out/result.txt
adb install -r "$APK" > out/install.txt 2>&1
adb logcat -c
adb shell am start -W -n $PKG/.app.MainActivity > out/start.txt 2>&1
sleep 12
adb exec-out screencap -p > out/01-first-launch.png
PID=$(adb shell pidof $PKG | tr -d '\r')
echo "running_after_launch=${PID:+yes}" >> out/result.txt

# Rotation: landscape then back to portrait
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 4
adb exec-out screencap -p > out/02-landscape.png
adb shell settings put system user_rotation 0
sleep 3
PID2=$(adb shell pidof $PKG | tr -d '\r')
echo "running_after_rotation=${PID2:+yes}" >> out/result.txt

# Restart
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/.app.MainActivity > /dev/null 2>&1
sleep 8
adb exec-out screencap -p > out/03-after-restart.png
PID3=$(adb shell pidof $PKG | tr -d '\r')
echo "running_after_restart=${PID3:+yes}" >> out/result.txt

adb logcat -d > out/logcat-full.txt
grep -E "FATAL EXCEPTION|AndroidRuntime|ANR in" out/logcat-full.txt > out/crashes.txt
echo "crash_lines=$(wc -l < out/crashes.txt)" >> out/result.txt
grep -B2 -A25 "FATAL EXCEPTION" out/logcat-full.txt | head -80 > out/crash-detail.txt
cat out/result.txt
if [ -z "$PID" ] || [ -z "$PID3" ] || [ -s out/crashes.txt ]; then exit 1; fi
exit 0
