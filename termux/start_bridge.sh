#!/data/data/com.termux/files/usr/bin/bash
set -eu

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

if ! command -v python >/dev/null 2>&1; then
    echo "Python bulunamadı. Kurulum: pkg install python"
    exit 1
fi

exec python "$SCRIPT_DIR/jack_bridge.py"
