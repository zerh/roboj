#!/bin/bash
# Tries this version on your own Mac, without GitHub: the tests, the speed, and the example on a new iPhone simulator.
# It writes in build/try and in the caches of Gradle and MobiVM, and deletes the simulator at the end.
cd "$(dirname "$0")/.." || exit 1
fail() { echo; echo "STOP: $1"; exit 1; }
[ "$(uname)" = Darwin ] || fail "this needs a Mac"
xcrun simctl help >/dev/null 2>&1 || fail "Xcode is missing, or was never opened. Open it once and accept its license"
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 21+ 2>/dev/null)}"
"$JAVA_HOME/bin/java" -version >/dev/null 2>&1 || fail "a JDK 21 or later is missing"
TYPE=$(xcrun simctl list devicetypes | grep -E '^iPhone 1[5-9] \(|^iPhone [2-9][0-9] \(' | tail -1 | sed 's/.*(\(com.apple[^)]*\)).*/\1/')
RUNTIME=$(xcrun simctl list runtimes | grep '^iOS' | grep -v unavailable | tail -1 | grep -o 'com.apple.*')
[ -n "$TYPE" ] && [ -n "$RUNTIME" ] || fail "no iPhone simulator. In Xcode: Settings, Components, install iOS"
OUT=build/try; rm -rf $OUT shots; mkdir -p $OUT

echo "1/4  Tests"
"$JAVA_HOME/bin/java" tools/Build.java test > $OUT/tests.txt 2>&1 || { tail -25 $OUT/tests.txt; fail "a test failed"; }
tail -1 $OUT/tests.txt

echo "2/4  Speed of the layout"
mkdir -p $OUT/bench
"$JAVA_HOME/bin/javac" -cp build/classes -d $OUT/bench tools/bench/roboj/ui/Bench.java && "$JAVA_HOME/bin/java" -cp $OUT/bench:build/classes roboj.ui.Bench | tee $OUT/speed.txt

echo "3/4  Building the iPhone app. The first time it takes several minutes, and shows nothing..."
export PROJECT=$OUT/shop
{ cp -R examples/shop $PROJECT && rm -rf $PROJECT/ios $PROJECT/android $PROJECT/build && python3 tools/ci-data.py $PROJECT && ./roboj prepare ios $PROJECT &&
  python3 tools/ci-ios-walk.py $PROJECT/ios/src/main/java/roboj/ios/RobojView.java &&
  (cd $PROJECT/ios && ./gradlew robovmInstall -Probovm.archs=arm64-simulator -Probovm.iosSkipSigning=true); } > $OUT/build.txt 2>&1 || { tail -25 $OUT/build.txt; fail "it did not build. The rest is in $OUT/build.txt"; }

echo "4/4  Walking through the app on ${RUNTIME##*.}: about two minutes"
DEVICE=$(xcrun simctl create "RoboJ test" "$TYPE" "$RUNTIME") || fail "could not create the simulator"
export DEVICE
trap 'xcrun simctl shutdown "$DEVICE" 2>/dev/null; xcrun simctl delete "$DEVICE" 2>/dev/null' EXIT
bash tools/ci-ios.sh > $OUT/walk.txt 2>&1; code=$?
grep -hoE '(layers: |walk: theme|walk: language|SIZE of|DATA |LIBRARY |MEDIA |MAP zoom 13.32).*' shots/ios-err.txt shots/ios-out.txt $OUT/walk.txt 2>/dev/null | grep -v '"' | sort -u
echo
if [ $code -eq 0 ]; then echo "RESULT on ${RUNTIME##*.}: all good"; else tail -8 $OUT/walk.txt; echo "RESULT on ${RUNTIME##*.}: FAILED. The details are in $OUT/walk.txt and in shots/"; fi
