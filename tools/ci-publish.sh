#!/bin/bash
# Publishes the captures in shots/ to the "screenshots" branch, next to those of the other phone.
set -e
ls shots/* >/dev/null 2>&1 || exit 0
git config --global user.name "github-actions[bot]"
git config --global user.email "41898282+github-actions[bot]@users.noreply.github.com"
for attempt in 1 2 3; do
  rm -rf /tmp/screenshots
  git clone -q --depth 1 -b screenshots "$URL" /tmp/screenshots || { git init -q -b screenshots /tmp/screenshots; git -C /tmp/screenshots remote add origin "$URL"; }
  rm -f /tmp/screenshots/$PHONE-*
  cp shots/* /tmp/screenshots/
  cd /tmp/screenshots
  git add -A
  git diff --cached --quiet && exit 0
  git commit -qm "Screenshots of $GITHUB_SHA"
  git push -q origin screenshots && exit 0
  cd - >/dev/null
  sleep 5
done
exit 1
