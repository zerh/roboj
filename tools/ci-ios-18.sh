#!/bin/bash
ID=com.example.shop
APP=examples/shop/ios/build/RoboJ.app
xcrun simctl list runtimes
xcodebuild -version
xcrun simctl shutdown all
if ! xcrun simctl list runtimes | grep -q "iOS 18"; then
  xcodebuild -downloadPlatform iOS -buildVersion 18.6 2>&1 | tail -3
  xcrun simctl list runtimes
fi
RT=$(xcrun simctl list runtimes | grep "iOS 18" | tail -1 | grep -o 'com.apple.*')
TYPE=$(xcrun simctl list devicetypes | grep "iPhone 16 (" | grep -o 'com.apple[^)]*')
for n in 1 2 3; do
  D=$(xcrun simctl create "old$n" "$TYPE" "$RT")
  xcrun simctl boot "$D"; xcrun simctl bootstatus "$D" -b >/dev/null
  xcrun simctl install "$D" "$APP"
  xcrun simctl launch --stdout="$PWD/out$n.txt" --stderr="$PWD/err$n.txt" "$D" $ID
  sleep 25
  echo "=== try $n"; grep -h "trace:\|walk:\|layers:\|DATA" "out$n.txt" "err$n.txt" | head -12
  P=$(pgrep -f "RoboJ.app/" | head -1); sample "$P" 2 -file "s$n.txt" >/dev/null 2>&1; echo "=== sample"; grep -n "Call graph" -A 45 "s$n.txt" | cut -c1-190
  xcrun simctl io "$D" screenshot "shots/old$n.png"
  xcrun simctl shutdown "$D"
done
