#!/bin/bash
# The command that people use, as they use it. It does not end until the app closes, so it goes behind.
set -e
./roboj run ios examples/shop > run-ios.txt 2>&1 &
RUN=$!
for i in $(seq 1 180); do
  sleep 5
  if grep -q "The app is open" run-ios.txt; then
    sleep 10
    cat run-ios.txt | tail -20
    xcrun simctl spawn booted launchctl list | grep com.example.shop
    xcrun simctl terminate booted com.example.shop
    wait $RUN || true
    exit 0
  fi
  kill -0 $RUN 2>/dev/null || break
done
cat run-ios.txt
exit 1
