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
# The app walks through itself (tools/ci-ios-walk.py); take a picture every few seconds.
for i in 1 2 3 4 5 6 7 8; do
  sleep 3
  xcrun simctl io "$DEVICE" screenshot shots/ios-$i.png
done
PID=$(pgrep -f "RoboJ.app/" | head -1); ps aux | grep -i "RoboJ.app" | head; sample $PID 3 -file shots/sample.txt || sudo sample $PID 3 -file shots/sample.txt || true; head -150 shots/sample.txt || true
xcrun simctl spawn "$DEVICE" log show --last 2m --predicate 'process == "Shop"' --style compact | tail -60 || true
xcrun simctl ui "$DEVICE" appearance dark
sleep 4
xcrun simctl io "$DEVICE" screenshot shots/ios-dark.png
cat shots/ios-out.txt shots/ios-err.txt || true
grep 'DATA OK' shots/ios-out.txt shots/ios-err.txt
if grep -E 'did not find|DIFFERENT' shots/ios-err.txt; then exit 1; fi
test "$(grep -c 'layers: same' shots/ios-err.txt)" -ge 3
if ! xcrun simctl spawn "$DEVICE" launchctl list | grep "$ID"; then
  sleep 20
  python3 tools/ci-crash.py | tee shots/ios-crash.txt
  exit 1
fi
