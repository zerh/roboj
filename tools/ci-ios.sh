#!/bin/bash
# Abre el ejemplo en el simulador de iPhone y falla si la app se cierra.
set -ex
mkdir -p shots
ID=com.ejemplo.tienda
BUILD=examples/tienda/ios/build
find $BUILD -maxdepth 3 | head -40
# robovmInstall deja el contenido de la app en una carpeta; el simulador la quiere terminada en .app
APP=$(find $BUILD -name '*.app' -type d | head -1)
if [ -z "$APP" ]; then
  APP=$BUILD/RoboJ.app
  cp -R "$(dirname "$(find $BUILD -name Info.plist | head -1)")" "$APP"
fi
test -f "$APP/Info.plist"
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
