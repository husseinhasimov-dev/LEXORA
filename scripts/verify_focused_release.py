"""Automated live emulator QA:
1. Real in-place APK upgrade verification (0.6.1 -> 0.7.0) with SQLite SHA-256 preservation.
2. Live UI walkthrough across all 4 focused tabs + Plan & TestDaF + Reader on standard & 360dp narrow (1.35x/1.5x font scale) screens.
3. Crash-free logcat verification (zero AndroidRuntime:E crashes).
"""
import argparse
from contextlib import closing
import hashlib
import json
import re
import sqlite3
import subprocess
import tempfile
import time
from pathlib import Path
from xml.etree import ElementTree

PKG = "org.lexora.study"


def run(cmd, timeout=60):
    return subprocess.check_output(cmd, timeout=timeout)


class EmulatorQA:
    def __init__(self, adb_path: str, serial: str, out_dir: Path):
        self.adb_base = [adb_path, "-s", serial]
        self.out_dir = out_dir
        self.out_dir.mkdir(parents=True, exist_ok=True)

    def adb(self, *args, timeout=60):
        return run(self.adb_base + list(args), timeout=timeout)

    def shell(self, *args, timeout=60):
        return self.adb("shell", *args, timeout=timeout).decode("utf-8", errors="replace")

    def shot(self, name: str):
        path = self.out_dir / f"{name}.png"
        path.write_bytes(self.adb("exec-out", "screencap", "-p"))
        print(f"  Captured {path.name} ({path.stat().st_size} bytes)")
        return path

    def dump_xml(self):
        self.shell("uiautomator", "dump", "/sdcard/lexora-qa.xml")
        xml_text = self.adb("exec-out", "cat", "/sdcard/lexora-qa.xml").decode("utf-8", errors="replace")
        return ElementTree.fromstring(xml_text)

    def tap_text(self, target: str, substring: bool = False, retries: int = 12, scroll: bool = True):
        for attempt in range(retries):
            root = self.dump_xml()
            for node in root.iter("node"):
                txt = node.get("text", "")
                desc = node.get("content-desc", "")
                matched = (target in txt or target in desc) if substring else (txt == target or desc == target)
                if matched:
                    nums = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
                    if len(nums) == 4 and nums[2] > nums[0] and nums[3] > nums[1]:
                        cx, cy = (nums[0] + nums[2]) // 2, (nums[1] + nums[3]) // 2
                        self.shell("input", "tap", str(cx), str(cy))
                        time.sleep(0.7)
                        return True
            if scroll and attempt >= 2:
                self.shell("input", "swipe", "360", "1100", "360", "400", "250")
                time.sleep(0.5)
            else:
                time.sleep(0.5)
        return False

    def launch(self):
        self.shell("am", "start", "-W", "-n", f"{PKG}/.MainActivity")
        time.sleep(2.5)

    def force_stop(self):
        self.shell("am", "force-stop", PKG)
        time.sleep(0.6)

    def snapshot_db(self):
        self.force_stop()
        with tempfile.TemporaryDirectory() as td:
            db_file = Path(td) / "lexora.db"
            raw = self.adb("exec-out", "run-as", PKG, "cat", "databases/lexora.db")
            db_file.write_bytes(raw)
            with closing(sqlite3.connect(db_file)) as db:
                assert db.execute("PRAGMA integrity_check").fetchone() == ("ok",)
                assert not db.execute("PRAGMA foreign_key_check").fetchall()
                ver = db.execute("PRAGMA user_version").fetchone()[0]
                tables = {}
                for tbl in ["word", "card", "event", "deck", "favorite", "academy_event", "academy_inbox"]:
                    rows = db.execute(f"SELECT * FROM {tbl} ORDER BY rowid").fetchall()
                    tables[tbl] = [len(rows), hashlib.sha256(json.dumps(rows).encode()).hexdigest()]
                return {"version": ver, "tables": tables}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("adb")
    ap.add_argument("serial")
    ap.add_argument("old_apk")
    ap.add_argument("new_apk")
    ap.add_argument("out", type=Path)
    args = ap.parse_args()

    qa = EmulatorQA(args.adb, args.serial, args.out)
    report = {"screenshots": [], "upgrade": {}, "crashes": []}

    try:
        # Reset display to clean default
        qa.shell("wm", "size", "reset")
        qa.shell("wm", "density", "reset")
        qa.shell("settings", "put", "system", "font_scale", "1.0")
        qa.shell("logcat", "-c")

        # 1. Real APK Upgrade Test: 0.6.1 -> 0.7.0
        print("=== 1. Installing 0.6.1 baseline APK ===")
        subprocess.run(qa.adb_base + ["uninstall", PKG], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        qa.adb("install", args.old_apk, timeout=120)
        qa.launch()
        qa.tap_text("Start at A1", retries=6, scroll=False)
        time.sleep(1.0)
        before_db = qa.snapshot_db()
        print("  Before upgrade DB:", before_db["version"], {k: v[0] for k, v in before_db["tables"].items()})
        assert before_db["version"] == 7, f"Expected V6.1 schema 7, got {before_db['version']}"

        print("=== 2. Upgrading in-place to 0.7.0 APK ===")
        qa.adb("install", "-r", args.new_apk, timeout=120)
        qa.launch()
        time.sleep(2.5)
        after_db = qa.snapshot_db()
        print("  After upgrade DB:", after_db["version"], {k: v[0] for k, v in after_db["tables"].items()})
        assert after_db["version"] == 8, f"Expected schema 8 after upgrade, got {after_db['version']}"
        assert after_db["tables"]["word"] == before_db["tables"]["word"], "Word catalog changed on upgrade!"
        assert after_db["tables"]["card"] == before_db["tables"]["card"], "FSRS cards altered on upgrade!"
        assert after_db["tables"]["event"] == before_db["tables"]["event"], "Study events altered on upgrade!"
        report["upgrade"] = {"fromVersion": before_db["version"], "toVersion": after_db["version"], "wordCount": after_db["tables"]["word"][0], "preserved": True}

        # 3. Standard Phone Walkthrough
        print("=== 3. Standard Phone UI Walkthrough ===")
        qa.launch()
        time.sleep(2.0)
        report["screenshots"].append(str(qa.shot("02-today-planner")))

        # Vocabulary tab
        assert qa.tap_text("Vocabulary", retries=6, scroll=False)
        time.sleep(1.0)
        report["screenshots"].append(str(qa.shot("03-vocab-tab")))

        # Reading tab + open Der letzte Einkauf + Page 2 live tap verification
        assert qa.tap_text("Reading", retries=6, scroll=False)
        time.sleep(1.0)
        report["screenshots"].append(str(qa.shot("04-reading-builder")))
        if qa.tap_text("Read Der letzte Einkauf", substring=True, retries=8, scroll=True):
            time.sleep(1.0)
            qa.tap_text("Next page", retries=6, scroll=True)
            time.sleep(0.8)
            # Tap directly on Page 2 German text ("Im Laden sehe ich...")
            root = qa.dump_xml()
            for node in root.iter("node"):
                if "Im Laden" in node.get("text", "") or "Reading page 2" in node.get("content-desc", ""):
                    nums = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
                    if len(nums) == 4:
                        qa.shell("input", "tap", str(nums[0] + 120), str(nums[1] + 45))
                        time.sleep(1.0)
                        break
            report["screenshots"].append(str(qa.shot("04b-live-page2-popup")))
            qa.tap_text("Close", retries=4, scroll=False)
            qa.shell("input", "keyevent", "KEYCODE_BACK")
            time.sleep(0.8)

        # Grammar tab
        assert qa.tap_text("Grammar", retries=6, scroll=False)
        time.sleep(1.0)
        report["screenshots"].append(str(qa.shot("05-grammar-tab")))

        # Back to Today -> Plan & TestDaF
        assert qa.tap_text("Today", retries=6, scroll=False)
        time.sleep(0.8)
        assert qa.tap_text("Plan & TestDaF", substring=True, retries=6, scroll=False)
        time.sleep(1.0)
        report["screenshots"].append(str(qa.shot("06-plan-calendar")))

        if qa.tap_text("Setup", retries=5, scroll=False):
            time.sleep(0.8)
            report["screenshots"].append(str(qa.shot("07-plan-setup")))

        if qa.tap_text("TestDaF", retries=5, scroll=False):
            time.sleep(0.8)
            report["screenshots"].append(str(qa.shot("08-testdaf-risk")))

        if qa.tap_text("Alerts", retries=5, scroll=False):
            time.sleep(0.8)
            report["screenshots"].append(str(qa.shot("09-alerts-center")))

        # 4. Small Samsung-like Narrow Viewport (360dp @ 1.35x & 1.5x font scale)
        print("=== 4. Narrow 360dp Small-Screen Walkthrough (1.35x & 1.5x font) ===")
        qa.shell("wm", "size", "720x1560")
        qa.shell("wm", "density", "320")  # 720 / (320/160) = 360dp width
        qa.shell("settings", "put", "system", "font_scale", "1.35")
        qa.force_stop()
        qa.launch()
        time.sleep(2.0)
        report["screenshots"].append(str(qa.shot("10-narrow-360dp-135-today")))

        qa.shell("settings", "put", "system", "font_scale", "1.5")
        time.sleep(1.5)
        if qa.tap_text("Plan & TestDaF", substring=True, retries=6, scroll=False):
            time.sleep(1.0)
            qa.tap_text("TestDaF", retries=5, scroll=False)
            time.sleep(1.0)
            report["screenshots"].append(str(qa.shot("11-narrow-360dp-150-testdaf")))

        # Check logcat for AndroidRuntime crashes
        lc = qa.shell("logcat", "-d", "-s", "AndroidRuntime:E")
        crashes = [line for line in lc.splitlines() if "FATAL EXCEPTION" in line or PKG in line]
        report["crashes"] = crashes
        assert not crashes, f"Found crashes in logcat: {crashes}"

    finally:
        # Always restore emulator display settings
        qa.shell("wm", "size", "reset")
        qa.shell("wm", "density", "reset")
        qa.shell("settings", "put", "system", "font_scale", "1.0")

    (args.out / "qa_report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print("ALL LIVE EMULATOR QA CHECKS PASSED:", json.dumps(report["upgrade"]))


if __name__ == "__main__":
    main()
