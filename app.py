import os, sys, time, threading, subprocess, glob
from pathlib import Path
import webview

NOWIN = getattr(subprocess, "CREATE_NO_WINDOW", 0)
SKIP = (".tmp", ".crdownload", ".part", ".partial")

def defender():
    found = sorted(glob.glob(os.path.expandvars(r"%ProgramData%\Microsoft\Windows Defender\Platform\*\MpCmdRun.exe")))
    return found[-1] if found else os.path.expandvars(r"%ProgramFiles%\Windows Defender\MpCmdRun.exe")

def run(cmd):
    try:
        r = subprocess.run(cmd, capture_output=True, text=True, errors="ignore", creationflags=NOWIN)
        return r.returncode, r.stdout.strip()
    except OSError as e:
        return -1, str(e)

def ps(command):
    return run(["powershell", "-NoProfile", "-Command", command])[1]

class Api:
    def __init__(self):
        self._log, self._busy, self._watch = [], "", True
        self._scanned = self._threats = 0
        self._realtime = "Checking"
        threading.Thread(target=self._monitor, daemon=True).start()
        threading.Thread(target=self._status, daemon=True).start()

    def _add(self, msg):
        self._log = [time.strftime("%H:%M  ") + msg] + self._log[:49]

    def _status(self):
        while True:
            v = ps("(Get-MpComputerStatus).RealTimeProtectionEnabled")
            self._realtime = {"True": "On", "False": "Off"}.get(v, "Unknown")
            time.sleep(15)

    def _files(self):
        out = {}
        for folder in ("Downloads", "Desktop"):
            for p in (Path.home() / folder).glob("*"):
                try:
                    if p.is_file() and p.suffix.lower() not in SKIP:
                        s = p.stat()
                        out[str(p)] = (s.st_size, s.st_mtime)
                except OSError:
                    pass
        return out

    def _monitor(self):
        done = prev = self._files()
        while True:
            time.sleep(3)
            now = self._files()
            if self._watch:
                for path, sig in now.items():
                    if done.get(path) != sig and prev.get(path) == sig:
                        self._scan_file(path)
                        done[path] = sig
            else:
                done = now
            prev = now

    def _scan_file(self, path):
        code, _ = run([defender(), "-Scan", "-ScanType", "3", "-File", path])
        name = os.path.basename(path)
        self._scanned += 1
        if code == 0:
            self._add("Scan finished: " + name)
        elif code == 2:
            self._threats += 1
            self._add("THREAT or action needed: " + name)
        else:
            self._add("Could not scan: " + name)

    def _job(self, label, args):
        if self._busy:
            return
        self._busy = label
        def work():
            self._add(label + " started")
            code, _ = run([defender()] + args)
            self._add(label + {0: " finished", 2: ": threat or action needed, open Windows Security"}.get(code, " failed"))
            self._busy = ""
        threading.Thread(target=work, daemon=True).start()

    def quick(self): self._job("Quick scan", ["-Scan", "-ScanType", "1"])
    def full(self): self._job("Full scan", ["-Scan", "-ScanType", "2"])
    def update(self): self._job("Definition update", ["-SignatureUpdate"])
    def toggle(self): self._watch = not self._watch
    def history(self):
        out = ps("Get-MpThreatDetection | Select-Object -Last 10 | ForEach-Object { \"$($_.InitialDetectionTime)  $($_.Resources -join ', ')\" }")
        for line in (out or "No detections returned by Defender").splitlines():
            self._add(line)
    def state(self):
        return dict(log=self._log, busy=self._busy, watch=self._watch, scanned=self._scanned,
                    threats=self._threats, realtime=self._realtime)

if __name__ == "__main__":
    base = Path(getattr(sys, "_MEIPASS", Path(__file__).parent))
    webview.create_window("V-Guard", str(base / "ui.html"), js_api=Api(), width=520, height=720, min_size=(400, 600))
    webview.start()
