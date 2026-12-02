# JACK 0.1 — ChatGPT UI Bridge

Target: Android 13+, min API 23, ARMv7-compatible APK.
Connection mode: existing ChatGPT Android app only. No OpenAI API.

## Architecture
- Android AccessibilityService watches only package `com.openai.chatgpt`.
- It detects the exact marker `[[JACK:RAM]]`.
- It sends a fixed task name (`ram`) to `127.0.0.1:8765`.
- The Termux Python bridge has a strict task allowlist; it never accepts arbitrary shell commands.
- The result is inserted into an empty ChatGPT composer as a draft. User presses Send.

## Build
GitHub Actions workflow is in `.github/workflows/android.yml`.
Push this project to a GitHub repository. The workflow builds a debug APK and uploads it as an artifact.

## Termux setup
In Termux:
```bash
pkg install python -y
mkdir -p ~/JACK
```
Copy `termux/jack_bridge.py` to `~/JACK/jack_bridge.py`, then run:
```bash
python ~/JACK/jack_bridge.py
```
Keep that Termux session running while testing.

## Android setup
1. Install the debug APK.
2. Open JACK and enable "JACK ChatGPT bağlantısı" in Android Accessibility settings.
3. Start the Termux bridge.
4. Open ChatGPT and send the protocol text in `docs/CHATGPT_PROTOCOL.md`.
5. Ask for a RAM measurement. JACK should place the result in the empty composer; inspect and send it manually.

## Security
This is a proof of concept. It only allows a fixed RAM-read task and binds the server to loopback. Do not expose port 8765 to LAN or the internet. No root commands are implemented.
