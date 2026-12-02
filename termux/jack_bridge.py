#!/data/data/com.termux/files/usr/bin/python
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
import subprocess

HOST = "127.0.0.1"
PORT = 8765

# Kesin izin listesi: istemciden shell komutu kabul edilmez.
TASKS = {
    "ram": [
        "/system/bin/sh", "-c",
        "echo '===== RAM ====='; "
        "grep -E 'MemTotal|MemFree|MemAvailable|Buffers|Cached|SwapTotal|SwapFree' /proc/meminfo; "
        "echo; echo '===== TERMUX FREE ====='; "
        "if command -v free >/dev/null 2>&1; then free -h; else echo 'free komutu yok'; fi"
    ]
}

class Handler(BaseHTTPRequestHandler):
    def _send(self, code, payload):
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        if self.path != "/run":
            return self._send(404, {"error": "not_found"})
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if length < 1 or length > 2048:
                return self._send(400, {"error": "invalid_length"})
            request = json.loads(self.rfile.read(length).decode("utf-8"))
            task = request.get("task")
            if task not in TASKS:
                return self._send(403, {"error": "task_not_allowed"})
            result = subprocess.run(
                TASKS[task], capture_output=True, text=True, timeout=5
            )
            output = (result.stdout + ("\n" + result.stderr if result.stderr else "")).strip()
            return self._send(200, {
                "task": task,
                "exit_code": result.returncode,
                "output": output[:12000]
            })
        except Exception as exc:
            return self._send(500, {"error": str(exc)})

    def log_message(self, fmt, *args):
        print("[JACK]", fmt % args)

if __name__ == "__main__":
    print(f"JACK bridge listening on http://{HOST}:{PORT}")
    print("Allowed task: ram | Ctrl+C to stop")
    HTTPServer((HOST, PORT), Handler).serve_forever()
