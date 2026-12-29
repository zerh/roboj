#!/bin/bash
# Opens the example on the emulator, walks through it and fails if the app closes.
set -ex
mkdir -p shots
ID=com.example.shop
adb install -r examples/shop/android/app/build/outputs/apk/debug/app-debug.apk
adb shell cmd uimode night no || true
adb shell pm grant $ID android.permission.CAMERA
# Those of Bluetooth have another name in each version.
for p in BLUETOOTH_SCAN BLUETOOTH_CONNECT ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION; do adb shell pm grant $ID android.permission.$p || true; done
adb logcat -c || true
adb shell am start -W -n $ID/roboj.android.MainActivity
sleep 6
shot() { adb exec-out screencap -p > "shots/android-$1.png"; }
size=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); W=${size%x*}; H=${size#*x}
tap() { adb shell input tap $((W * $1 / 100)) $((H * $2 / 100)); sleep 2; }
shot 1-products
tap 90 14; shot 2-new
tap 40 21; adb shell input text "Rice"; sleep 2; shot 3-keyboard
adb shell input keyevent BACK; sleep 2; tap 5 8
# The button of the phone goes back one screen, and does not leave the app.
tap 90 14; adb shell input keyevent BACK; sleep 2
adb shell dumpsys activity activities | grep -i "resumedactivity" | grep "$ID"
tap 50 93; shot 4-orders
# adb has no two fingers, but it can tap twice: the first tap and its echo arrive close enough.
adb shell "input tap $((W / 2)) $((H * 22 / 100)) & input tap $((W / 2)) $((H * 22 / 100)); wait"; sleep 2
adb shell input swipe $((W / 2)) $((H * 22 / 100)) $((W / 4)) $((H * 18 / 100)) 400; sleep 2; shot 4-map
tap 83 93; sleep 7; shot 4-video
adb shell cmd uimode night yes; sleep 3; shot 5-dark
# To another app and back.
made() { adb logcat -b events -d | grep -c "on_create_called.*roboj.android.MainActivity" || true; }
before=$(made)
adb shell input keyevent HOME; sleep 3
adb shell monkey -p $ID -c android.intent.category.LAUNCHER 1; sleep 4; shot 6-back
# A link with the app open, which goes to the same activity, and another one that starts it.
adb shell "am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d 'shop://open/##one'"; sleep 3
test "$(made)" = "$before"
adb logcat -d > shots/logcat.txt
grep -A30 "FATAL EXCEPTION" shots/logcat.txt && exit 1
grep "DATA " shots/logcat.txt
grep -q "DATA OK" shots/logcat.txt
grep "LIBRARY " shots/logcat.txt
grep -q "LIBRARY OK" shots/logcat.txt
grep "MEDIA" shots/logcat.txt || true
grep -q "MEDIA OK audio" shots/logcat.txt
grep -q "MEDIA OK video" shots/logcat.txt
grep -h "WEB \|PLUGIN " shots/logcat.txt || true
grep "CAMERA " shots/logcat.txt || true
grep -hq "CAMERA OK photo of [0-9][0-9][0-9][0-9]" shots/logcat.txt
# The emulator of Android 8 does not have a browser, and the app says so without closing.
if ! grep "WEB error Android System WebView is not enabled" shots/logcat.txt; then
  grep -hq "WEB PAGE OK" shots/logcat.txt
  grep -hq "WEB waited" shots/logcat.txt
  grep -hq "WEB RUN OK Check" shots/logcat.txt
  grep -hq "WEB title Check at check.html" shots/logcat.txt
fi
grep -hq "PLUGIN biometrics" shots/logcat.txt
grep "PHONE " shots/logcat.txt || true
grep -hq "PHONE battery Charge\[percent=[0-9]" shots/logcat.txt
grep -hq "PHONE BLUETOOTH OK" shots/logcat.txt
grep -hq "PLUGIN mine on [A-Za-z]" shots/logcat.txt
grep "MAP zoom" shots/logcat.txt | tail -1
grep -q "MAP zoom" shots/logcat.txt
# What Android did with the activity, to compare it.
{ grep -E "STATE (ACTIVE|COVERED|HIDDEN)" shots/logcat.txt; adb logcat -b events -d | grep -E "wm_(on_|relaunch).*(shop|roboj)"; } | cut -c1-160 | sort -k2,2 || true
# Coming back finds the same one. Android would open another over it.
test "$(made)" = "$before"
states=$(grep -oE "STATE (ACTIVE|COVERED|HIDDEN)" shots/logcat.txt | cut -d' ' -f2 | tr '\n' ' '); echo "states: $states"
[[ "$states" == "ACTIVE "*"HIDDEN "*"ACTIVE " ]]
if grep "could not load the map" shots/logcat.txt; then exit 1; fi
adb shell pidof $ID
grep -q "LINK open #one" shots/logcat.txt
adb shell am force-stop $ID; sleep 2
adb shell "am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d 'shop://closed/#two'"; sleep 6
adb logcat -d | grep "LINK closed two"
