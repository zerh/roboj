#!/bin/bash
# Installs RoboJ, creates an app and opens the simulator.
set -ex
mkdir -p shots
export ROBOJ_JAR="$PWD/roboj.jar" HOME="$(mktemp -d)" SHELL=/bin/zsh
[ "$(uname)" = Linux ] && export SHELL=/bin/bash
sh < docs/install.sh
ls "$HOME/.roboj"
eval "$(grep -h roboj "$HOME/.zshrc" "$HOME/.bashrc" 2>/dev/null)"
shots="$PWD/shots"
cd "$(mktemp -d)"
roboj version
roboj create my-app
cd my-app
roboj test
roboj check
roboj add com.google.code.gson:gson
ls lib
test -f lib/libraries.txt
roboj check
roboj remove gson
[ "$(ls lib)" = roboj.jar ]
if [ "$(uname)" = Linux ]; then
  sudo apt-get install -y xvfb imagemagick >/dev/null
  Xvfb :7 -screen 0 700x1000x24 & sleep 2; export DISPLAY=:7
fi
roboj dev > dev.log 2>&1 & sleep 15
if [ "$(uname)" = Linux ]; then import -window root "$shots/desktop-Linux.png"; else screencapture -x "$shots/desktop-macOS.png" || true; fi
cat dev.log
pgrep -f 'roboj.jar dev'
pkill -f 'roboj.jar dev'
