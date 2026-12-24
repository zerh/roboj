#!/bin/bash
# Opens the app many times and photographs the threads of the one that gets stuck.
ID=com.example.shop
APP=examples/shop/ios/build/RoboJ.app
xcrun simctl shutdown all
D=$(xcrun simctl list devices available | grep -E 'iPhone' | head -1 | grep -oE '[0-9A-F-]{36}')
stuck=0
for boot in 1 2 3 4; do
  xcrun simctl boot "$D"; xcrun simctl bootstatus "$D" -b >/dev/null
  xcrun simctl install "$D" "$APP"
  for n in 1 2 3 4 5 6; do
    rm -f out.txt err.txt
    P=$(xcrun simctl launch --terminate-running-process --stdout="$PWD/out.txt" --stderr="$PWD/err.txt" "$D" $ID | grep -oE '[0-9]+$')
    for t in $(seq 1 20); do sleep 1; grep -q "layers:" err.txt && break; done
    if grep -q "layers:" err.txt; then echo "=== $boot.$n fine: $(grep -h 'layers:' err.txt | head -1)"; continue; fi
    stuck=$((stuck + 1)); echo "=== $boot.$n STUCK pid $P"; cat err.txt; ps -p "$P"
    sample "$P" 2 -file s.txt >/dev/null 2>&1; grep -A 400 "Call graph" s.txt | cut -c1-200 | head -260
    [ $stuck -ge 2 ] && exit 1
  done
  xcrun simctl shutdown "$D"
done
echo "=== stuck $stuck"
