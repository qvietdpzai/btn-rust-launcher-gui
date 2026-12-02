#!/bin/sh
# Installs BTN Rust Launcher on Linux (x86-64) or macOS (Apple Silicon), for this user only.
#   curl -fsSL https://github.com/qvietdpzai/btn-rust-launcher-gui/releases/latest/download/install.sh | sh
# Linux: ~/.local/share/btn-rust-launcher, `btn-rust-launcher` in ~/.local/bin, and
# the launcher adds itself to the applications menu when it first starts.
# macOS: ~/Applications/BTN Rust Launcher/, `btn-rust-launcher` in ~/.local/bin.
set -eu

REPO="qvietdpzai/btn-rust-launcher-gui"
BASE="https://github.com/$REPO/releases/latest/download"

case "$(uname -s)" in
  Linux)
    ASSET="horizon-launcher-linux-x86_64.tar.gz"
    DIR="${XDG_DATA_HOME:-$HOME/.local/share}/btn-rust-launcher"
    ;;
  Darwin)
    ASSET="horizon-launcher-macos-arm64.zip"
    DIR="$HOME/Applications/BTN Rust Launcher"
    ;;
  *)
    echo "Unsupported system: $(uname -s). On Windows run install.ps1." >&2
    exit 1
    ;;
esac

echo "BTN Rust Launcher"
echo "  Downloading $ASSET"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
curl -fL --progress-bar "$BASE/$ASSET" -o "$TMP/$ASSET"

mkdir -p "$DIR"
case "$ASSET" in
  *.tar.gz) tar -xzf "$TMP/$ASSET" -C "$TMP" ;;
  *.zip) (cd "$TMP" && unzip -q "$ASSET") ;;
esac
if [ -f "$TMP/btn-rust-launcher" ]; then
  mv -f "$TMP/btn-rust-launcher" "$DIR/btn-rust-launcher"
else
  mv -f "$TMP/horizon-launcher" "$DIR/btn-rust-launcher"
fi
chmod +x "$DIR/btn-rust-launcher"
# macOS asks before opening downloaded programs that aren't notarized.
if [ "$(uname -s)" = Darwin ]; then
  xattr -dr com.apple.quarantine "$DIR" 2>/dev/null || true
fi

mkdir -p "$HOME/.local/bin"
ln -sf "$DIR/btn-rust-launcher" "$HOME/.local/bin/btn-rust-launcher"
echo "  Installed in $DIR"
echo "  Start it with: btn-rust-launcher"
case ":$PATH:" in
  *":$HOME/.local/bin:"*) ;;
  *) echo "  (~/.local/bin is not on your PATH: add it, or run $DIR/btn-rust-launcher)" ;;
esac
echo "  Next: open the launcher, press Prepare (it uses your Minecraft 26.3), then Play."
