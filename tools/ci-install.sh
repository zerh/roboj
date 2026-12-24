#!/bin/bash
# Installs RoboJ as a person without Java would, creates an app and opens the simulator.
set -ex
mkdir -p shots
export ROBOJ_JAR="$PWD/roboj.jar" HOME="$(mktemp -d)" SHELL=/bin/zsh
unset JAVA_HOME
if [ "$(uname)" = Linux ]; then export SHELL=/bin/bash; sudo mv /usr/lib/jvm /usr/lib/jvm-hidden || true; fi
PATH="$(echo "$PATH" | tr ':' '\n' | grep -vi 'java\|jdk' | paste -sd: -)"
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
if [ "$(uname)" = Linux ]; then
  sudo apt-get install -y xvfb imagemagick >/dev/null
  Xvfb :7 -screen 0 700x1000x24 & sleep 2; export DISPLAY=:7
fi
roboj dev > dev.log 2>&1 & sleep 15
if [ "$(uname)" = Linux ]; then import -window root "$shots/desktop-Linux.png"; else screencapture -x "$shots/desktop-macOS.png" || true; fi
cat dev.log
pgrep -f 'roboj.jar dev'
pkill -f 'roboj.jar dev'
