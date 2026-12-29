#!/bin/bash
# Opens the example on the iPhone simulator and fails if the app closes.
set -ex
mkdir -p shots
ID=com.example.shop
BUILD=${PROJECT:-examples/shop}/ios/build
# robovmInstall leaves the app contents in a folder; the simulator wants its name to end in .app
APP=$BUILD/RoboJ.app
rm -rf "$APP" && cp -R $BUILD/robovm-build/robovm "$APP"
test -f "$APP/Info.plist"
# DEVICE can come from outside: see tools/try-mac.sh
DEVICE=${DEVICE:-$(xcrun simctl list devices available | grep -E 'iPhone' | head -1 | grep -oE '[0-9A-F-]{36}')}
xcrun simctl boot "$DEVICE" || true
xcrun simctl bootstatus "$DEVICE" -b
xcrun simctl install "$DEVICE" "$APP"
xcrun simctl launch --stdout="$PWD/shots/ios-out.txt" --stderr="$PWD/shots/ios-err.txt" "$DEVICE" $ID
# The app walks through itself (tools/ci-ios-walk.py); take a picture every few seconds.
for i in $(seq 1 22); do
  sleep 3
  xcrun simctl io "$DEVICE" screenshot shots/ios-$i.png
done
xcrun simctl ui "$DEVICE" appearance dark
sleep 4
xcrun simctl io "$DEVICE" screenshot shots/ios-dark.png
# To another app and back.
xcrun simctl launch "$DEVICE" com.apple.Preferences
sleep 5
xcrun simctl launch "$DEVICE" $ID
sleep 5
xcrun simctl io "$DEVICE" screenshot shots/ios-back.png
# iOS asks before opening it, and nobody is there to answer. This is what it writes when someone says yes.
xcrun simctl spawn "$DEVICE" defaults write com.apple.launchservices.schemeapproval 'com.apple.CoreSimulator.CoreSimulatorBridge-->shop' $ID || true
xcrun simctl openurl "$DEVICE" 'shop://open/#one' || true
sleep 5
xcrun simctl io "$DEVICE" screenshot shots/ios-link.png
cat shots/ios-out.txt shots/ios-err.txt || true
grep -h "LINK open one" shots/ios-out.txt shots/ios-err.txt || echo "the link did not arrive: see ios-link.png"
states=$(cat shots/ios-out.txt shots/ios-err.txt | grep -oE "STATE (ACTIVE|COVERED|HIDDEN)" | cut -d' ' -f2 | tr '\n' ' '); echo "states: $states"
[[ "$states" == "ACTIVE "*"HIDDEN "*"ACTIVE " ]]
du -sk "$APP" | awk '{print "SIZE of the app for the simulator: " $1 / 1024 " MB"}'
grep 'walk: theme true true' shots/ios-err.txt
grep 'walk: language es.* 9 de marzo de 2026, RD\$1,234.50' shots/ios-err.txt
grep 'DATA OK' shots/ios-out.txt shots/ios-err.txt
grep -h 'LIBRARY ' shots/ios-out.txt shots/ios-err.txt
grep -h 'LIBRARY OK' shots/ios-out.txt shots/ios-err.txt
grep -h 'MEDIA' shots/ios-out.txt shots/ios-err.txt || true
grep -h 'MEDIA OK audio' shots/ios-out.txt shots/ios-err.txt
grep -h 'MEDIA OK video' shots/ios-out.txt shots/ios-err.txt
grep -h "WEB \|PLUGIN " shots/ios-out.txt shots/ios-err.txt || true
# The simulator has no camera, and the app says so without closing.
grep -h "CAMERA error This phone has no camera" shots/ios-out.txt shots/ios-err.txt
grep -hq "WEB PAGE OK" shots/ios-out.txt shots/ios-err.txt
grep -hq "WEB waited" shots/ios-out.txt shots/ios-err.txt
grep -hq "WEB RUN OK Check" shots/ios-out.txt shots/ios-err.txt
grep -hq "WEB title Check at check.html" shots/ios-out.txt shots/ios-err.txt
grep -hq "PLUGIN biometrics" shots/ios-out.txt shots/ios-err.txt
grep -h "PHONE " shots/ios-out.txt shots/ios-err.txt || true
grep -hq "PHONE battery Charge" shots/ios-out.txt shots/ios-err.txt
grep -hq "PHONE BLUETOOTH OK" shots/ios-out.txt shots/ios-err.txt
grep -hq "PLUGIN mine on [A-Za-z]" shots/ios-out.txt shots/ios-err.txt
grep 'MAP zoom 13\.[1-9]' shots/ios-out.txt shots/ios-err.txt | tail -1
grep 'MAP zoom 13\.[1-9]' shots/ios-out.txt shots/ios-err.txt > /dev/null
if grep 'could not load the map' shots/ios-err.txt; then exit 1; fi
if grep -E 'did not find|DIFFERENT' shots/ios-err.txt; then exit 1; fi
test "$(grep -c 'layers: same' shots/ios-err.txt)" -ge 5
if ! xcrun simctl spawn "$DEVICE" launchctl list | grep "$ID"; then
  sleep 20
  python3 tools/ci-crash.py | tee shots/ios-crash.txt
  exit 1
fi
