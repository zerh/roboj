#!/bin/bash
# Opens the example on one iPhone of each version of iOS installed here, and tells which SQLite it has.
set -e
ID=com.example.shop
APP=examples/shop/ios/build/RoboJ.app
xcrun simctl shutdown all
xcrun simctl list devices available -j | python3 -c "
import json, sys
for runtime, devices in json.load(sys.stdin)['devices'].items():
    phones = [d['udid'] for d in devices if d['name'].startswith('iPhone')]
    if '.iOS-' in runtime and phones: print(runtime.split('.iOS-')[1].replace('-', '.'), phones[0])
" | while read -r version device; do
  xcrun simctl boot "$device" </dev/null
  xcrun simctl bootstatus "$device" -b </dev/null >/dev/null
  xcrun simctl install "$device" "$APP" </dev/null
  xcrun simctl launch --stdout="$PWD/out.txt" --stderr="$PWD/err.txt" "$device" $ID </dev/null
  sleep 15
  echo "iOS $version: $(cat out.txt err.txt | grep 'DATA ' || echo 'DATA nothing')"
  xcrun simctl shutdown "$device" </dev/null
done
