#!/bin/bash
# Opens the example on the iPhone simulator and fails if the app closes.
set -ex
mkdir -p shots
ID=com.example.shop
BUILD=examples/shop/ios/build
# robovmInstall leaves the app contents in a folder; the simulator wants its name to end in .app
APP=$BUILD/RoboJ.app
rm -rf "$APP" && cp -R $BUILD/robovm-build/robovm "$APP"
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
xcrun simctl io "$DEVICE" screenshot shots/ios-2-dark.png
cat shots/ios-out.txt shots/ios-err.txt || true
xcrun simctl spawn "$DEVICE" launchctl list | grep "$ID"
