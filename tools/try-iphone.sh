#!/bin/bash
# Opens the example many times on a new iPhone simulator, to see whether it ever gets stuck.
# It only writes in this folder and in the caches of Gradle and MobiVM, and deletes the simulator at the end.
cd "$(dirname "$0")/.." || exit 1
fail() { echo; echo "STOP: $1"; exit 1; }
[ "$(uname)" = Darwin ] || fail "this needs a Mac"
xcrun simctl help >/dev/null 2>&1 || fail "Xcode is missing, or was never opened. Open it once and accept its license"
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 21+ 2>/dev/null)}"
"$JAVA_HOME/bin/java" -version >/dev/null 2>&1 || fail "a JDK 21 or later is missing"
TYPE=$(xcrun simctl list devicetypes | grep -E '^iPhone 1[5-9] \(|^iPhone [2-9][0-9] \(' | tail -1 | sed 's/.*(\(com.apple[^)]*\)).*/\1/')
RUNTIME=$(xcrun simctl list runtimes | grep '^iOS' | grep -v unavailable | tail -1 | grep -o 'com.apple.*')
[ -n "$TYPE" ] && [ -n "$RUNTIME" ] || fail "no iPhone simulator. In Xcode: Settings, Components, install iOS"

echo "1/3  Building the app. The first time it takes several minutes..."
ID=com.example.shop IOS=examples/shop/ios
{ "$JAVA_HOME/bin/java" tools/Build.java && git checkout -q -- examples && rm -rf $IOS && python3 tools/ci-data.py examples/shop && ./roboj prepare ios examples/shop &&
  python3 tools/ci-ios-walk.py $IOS/src/main/java/roboj/ios/RobojView.java &&
  (cd $IOS && ./gradlew robovmInstall -Probovm.archs=arm64-simulator -Probovm.iosSkipSigning=true); } > try-build.txt 2>&1 || { tail -25 try-build.txt; fail "it did not build. The rest is in try-build.txt"; }
APP=$IOS/build/RoboJ.app
rm -rf $APP && cp -R $IOS/build/robovm-build/robovm $APP

echo "2/3  Starting ${RUNTIME##*.}..."
D=$(xcrun simctl create "RoboJ test" "$TYPE" "$RUNTIME") || fail "could not create the simulator"
trap 'xcrun simctl shutdown "$D" 2>/dev/null; xcrun simctl delete "$D" 2>/dev/null' EXIT
xcrun simctl boot "$D"; xcrun simctl bootstatus "$D" -b >/dev/null; xcrun simctl install "$D" "$APP" || fail "could not install the app"

echo "3/3  Opening it 20 times"
fine=0 stuck=0 different=0
for n in $(seq 1 20); do
  rm -f out.txt err.txt
  P=$(xcrun simctl launch --terminate-running-process --stdout="$PWD/out.txt" --stderr="$PWD/err.txt" "$D" $ID | grep -oE '[0-9]+$')
  for t in $(seq 1 20); do sleep 1; grep -q 'layers:' err.txt 2>/dev/null && break; done
  if grep -q 'layers: same' err.txt 2>/dev/null; then fine=$((fine + 1)); echo "     $n fine"
  elif grep -q 'layers:' err.txt 2>/dev/null; then different=$((different + 1)); echo "     $n DIFFERENT"
  else stuck=$((stuck + 1)); echo "     $n STUCK"; sample "$P" 2 -file "stuck-$n.txt" >/dev/null 2>&1; fi
done
echo; echo "RESULT on ${RUNTIME##*.}: $fine fine, $stuck stuck, $different different"
[ $stuck -eq 0 ] || echo "Send the files stuck-*.txt of this folder: $PWD"
