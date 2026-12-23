#!/bin/bash
# Abre el ejemplo en el emulador, lo recorre y falla si la app se cierra.
set -ex
mkdir -p shots
ID=com.ejemplo.tienda
adb install -r examples/tienda/android/app/build/outputs/apk/debug/app-debug.apk
adb shell cmd uimode night no || true
adb logcat -c
adb shell am start -W -n $ID/roboj.android.MainActivity
sleep 6
shot() { adb exec-out screencap -p > "shots/android-$1.png"; }
size=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); W=${size%x*}; H=${size#*x}
tap() { adb shell input tap $((W * $1 / 100)) $((H * $2 / 100)); sleep 2; }
shot 1-productos
tap 90 14; shot 2-nuevo
tap 50 24; adb shell input text "Arroz"; sleep 2; shot 3-teclado
adb shell input keyevent BACK; sleep 2; adb shell input keyevent BACK; sleep 2
tap 50 93; shot 4-pedidos
adb shell cmd uimode night yes; sleep 3; shot 5-oscuro
adb logcat -d > shots/logcat.txt
grep -A30 "FATAL EXCEPTION" shots/logcat.txt && exit 1
adb shell pidof $ID
