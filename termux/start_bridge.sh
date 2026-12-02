#!/data/data/com.termux/files/usr/bin/bash
set -eu
cd "$HOME"
mkdir -p "$HOME/JACK"
if ! command -v python >/dev/null 2>&1; then
    echo "Python is not installed. Run: pkg install python"
    exit 1
fi
exec python "$HOME/JACK/jack_bridge.py"
