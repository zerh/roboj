#!/bin/sh
# Installs RoboJ on macOS and Linux:
#   curl -fsSL https://zerh.github.io/roboj/install.sh | sh
#
# Everything goes to ~/.roboj, without sudo. To uninstall, delete that folder.
# Run it again, or "roboj update", to get the latest version.
set -eu

HOME_DIR="${ROBOJ_HOME:-$HOME/.roboj}"
JAR="${ROBOJ_JAR:-https://github.com/zerh/roboj/releases/latest/download/roboj.jar}"

say() { printf '%s\n' "$*"; }
fail() { printf 'RoboJ: %s\n' "$*" >&2; exit 1; }

download() { # address, file
  case "$1" in
    http*) if command -v curl >/dev/null 2>&1; then curl -fL --progress-bar --retry 3 -o "$2" "$1"; else wget -q -O "$2" "$1"; fi ;;
    *) cp "$1" "$2" ;;
  esac || fail "could not download $1"
}

# A folder holds a usable JDK if it has a compiler and is version 25 or later.
is_jdk() {
  [ -x "$1/bin/javac" ] || return 1
  major="$("$1/bin/javac" -version 2>&1 | sed -n 's/^javac \([0-9]*\).*/\1/p')"
  [ "${major:-0}" -ge 25 ]
}

find_jdk() {
  [ -n "${JAVA_HOME:-}" ] && is_jdk "$JAVA_HOME" && { say "$JAVA_HOME"; return; }
  if [ "$OS" = mac ]; then
    found="$(/usr/libexec/java_home -v 25+ 2>/dev/null || true)"
    [ -n "$found" ] && is_jdk "$found" && say "$found"
  elif command -v javac >/dev/null 2>&1; then
    found="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
    is_jdk "$found" && say "$found"
  fi
  return 0
}

install_jdk() {
  case "$(uname -m)" in
    x86_64 | amd64) arch=x64 ;;
    arm64 | aarch64) arch=aarch64 ;;
    *) fail "no JDK 25 for $(uname -m). Install one yourself and run this again." ;;
  esac
  say "Downloading Java 25 (only the first time)"
  download "https://api.adoptium.net/v3/binary/latest/25/ga/$OS/$arch/jdk/hotspot/normal/eclipse" "$TMP/jdk.tar.gz"
  mkdir "$TMP/jdk"
  tar -xzf "$TMP/jdk.tar.gz" -C "$TMP/jdk" --strip-components=1 || fail "the Java download is damaged; run this again"
  rm -rf "$HOME_DIR/jdk"
  mv "$TMP/jdk" "$HOME_DIR/jdk"
}

add_to_path() {
  case ":$PATH:" in *":$HOME_DIR/bin:"*) return ;; esac
  NEW_SHELL=yes
  case "${SHELL:-}" in
    */fish)
      mkdir -p "$HOME/.config/fish/conf.d"
      say "fish_add_path \"$HOME_DIR/bin\"" > "$HOME/.config/fish/conf.d/roboj.fish"
      return ;;
    */zsh) files="$HOME/.zshrc" ;;
    */bash) files="$HOME/.bashrc"; [ "$OS" = mac ] && files="$HOME/.bash_profile" ;;
    *) files="$HOME/.profile" ;;
  esac
  grep -qs "$HOME_DIR/bin" "$files" || printf '\n# RoboJ\nexport PATH="%s/bin:$PATH"\n' "$HOME_DIR" >> "$files"
}

main() {
  case "$(uname -s)" in
    Darwin) OS=mac ;;
    Linux) OS=linux; [ -f /etc/alpine-release ] && OS=alpine-linux ;;
    *) fail "this script is for macOS and Linux. On Windows use install.ps1." ;;
  esac
  mkdir -p "$HOME_DIR/bin"
  TMP="$(mktemp -d "$HOME_DIR/tmp.XXXXXX")"
  trap 'rm -rf "$TMP"' EXIT
  trap 'exit 1' INT TERM

  say "Downloading RoboJ"
  download "$JAR" "$TMP/roboj.jar"

  own="$HOME_DIR/jdk"
  [ "$OS" = mac ] && own="$own/Contents/Home"
  if is_jdk "$own"; then jdk="$own"; else jdk="$(find_jdk)"; fi
  if [ -z "$jdk" ]; then install_jdk; jdk="$own"; fi
  "$jdk/bin/java" -jar "$TMP/roboj.jar" version >/dev/null || fail "Java could not start RoboJ; run this again"

  mv -f "$TMP/roboj.jar" "$HOME_DIR/roboj.jar"
  cat > "$TMP/roboj" <<LAUNCHER
#!/bin/sh
if [ "\${1:-}" = update ]; then
  curl -fsSL https://zerh.github.io/roboj/install.sh | sh
  exit
fi
if [ ! -x "$jdk/bin/java" ]; then
  echo "RoboJ: Java is no longer in $jdk. Run the installer again: https://zerh.github.io/roboj/" >&2
  exit 1
fi
exec "$jdk/bin/java" -Droboj.installed=true -jar "$HOME_DIR/roboj.jar" "\$@"
LAUNCHER
  chmod +x "$TMP/roboj"
  mv -f "$TMP/roboj" "$HOME_DIR/bin/roboj"

  NEW_SHELL=
  add_to_path
  say ""
  say "$("$HOME_DIR/bin/roboj" version) is ready.${NEW_SHELL:+ Open a new terminal and try:}"
  say ""
  say "  roboj create my-app"
  say "  cd my-app"
  say "  roboj dev"
}

main
