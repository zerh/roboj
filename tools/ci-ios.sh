#!/bin/bash
# Abre el ejemplo en el simulador de iPhone y falla si la app se cierra.
set -ex
mkdir -p shots
ID=com.ejemplo.tienda
APP=$(find examples/tienda/ios/build -name '*.app' -type d | head -1)
DEVICE=$(xcrun simctl list devices available | grep -E 'iPhone' | head -1 | grep -oE '[0-9A-F-]{36}')
xcrun simctl boot "$DEVICE" || true
xcrun simctl bootstatus "$DEVICE" -b
xcrun simctl install "$DEVICE" "$APP"
xcrun simctl launch --stdout="$PWD/shots/ios-out.txt" --stderr="$PWD/shots/ios-err.txt" "$DEVICE" $ID
sleep 15
xcrun simctl io "$DEVICE" screenshot shots/ios-1.png
xcrun simctl ui "$DEVICE" appearance dark
sleep 4
xcrun simctl io "$DEVICE" screenshot shots/ios-2-oscuro.png
cat shots/ios-out.txt shots/ios-err.txt || true
xcrun simctl spawn "$DEVICE" launchctl list | grep "$ID"
