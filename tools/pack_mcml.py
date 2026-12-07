#!/usr/bin/env python3
"""
tools/pack_mcml.py — R-3: упаковка MCML-страниц (type23_*) из корпуса
ehres-extracted/{black,green}-full в assets/mcml/<theme>/.

Байты не трогаем (md5-гейт REQ-001). Существующие файлы сверяются по md5:
совпадают — kept, отличаются — EXISTS_DIFFERENT (не трогаем, не угадываем).

Запуск:
  python3 tools/pack_mcml.py --corpus /home/ot/wmc-artifacts/ehres-extracted \
      --out-root app/src/main/assets/mcml --report tools/pack_mcml_report.json
"""
import argparse
import hashlib
import json
import os
import shutil
import sys


def md5(path):
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--corpus", required=True)
    ap.add_argument("--out-root", required=True)
    ap.add_argument("--report", default=None)
    args = ap.parse_args()

    report = {"themes": {}}
    rc = 0
    for theme in ("black", "green"):
        src_dir = os.path.join(args.corpus, f"{theme}-full")
        out_dir = os.path.join(args.out_root, theme)
        os.makedirs(out_dir, exist_ok=True)
        new = kept = bad = 0
        entries = []
        for name in sorted(os.listdir(src_dir)):
            if not name.startswith("type23_"):
                continue
            src = os.path.join(src_dir, name)
            dst = os.path.join(out_dir, name)
            m = md5(src)
            if os.path.exists(dst):
                if md5(dst) == m:
                    kept += 1
                    entries.append({"name": name, "status": "kept"})
                else:
                    bad += 1
                    rc = 1
                    entries.append({"name": name, "status": "EXISTS_DIFFERENT", "md5": m})
                continue
            shutil.copy2(src, dst)
            assert md5(dst) == m  # md5-гейт
            new += 1
            entries.append({"name": name, "status": "new", "md5": m})
        report["themes"][theme] = {"new": new, "kept": kept, "bad": bad, "entries": entries}
        print(f"[{theme}] new={new} kept={kept} bad={bad}")

    if args.report:
        with open(args.report, "w", encoding="utf-8") as f:
            json.dump(report, f, ensure_ascii=False, indent=1)
        print(f"report -> {args.report}")
    return rc


if __name__ == "__main__":
    sys.exit(main())
