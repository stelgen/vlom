#!/usr/bin/env python3
"""
tools/pack_pn_bins.py — R-1 (QUICKLINK bins): упаковка *.PN.bin из корпуса
ehres-extracted/{black,green}-full в assets/images/<theme>/.

PN.bin = контейнер, внутри которого ЛЕЖИТ голый PNG (проверено: file(1)
определяет "PNG image data, 258x145"). Преобразование = только переименование,
байты не трогаем (md5-гейт REQ-001: перекодировка запрещена).

Схема имени: <имя>.PN.bin -> <имя>.PNG.png (как в blue-full).

Запуск:
  python3 tools/pack_pn_bins.py --corpus /home/ot/wmc-artifacts/ehres-extracted \
      --out-root app/src/main/assets/images --report tools/pack_pn_report.json

Использует только stdlib.
"""
import argparse
import hashlib
import json
import os
import shutil
import sys

PNG_SIG = b"\x89PNG\r\n\x1a\n"


def md5(path: str) -> str:
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--corpus", required=True, help="ehres-extracted root")
    ap.add_argument("--out-root", required=True, help="assets/images root")
    ap.add_argument("--report", default=None)
    args = ap.parse_args()

    themes = {}
    for t in ("black", "green"):
        d = os.path.join(args.corpus, f"{t}-full")
        if not os.path.isdir(d):
            print(f"SKIP: no corpus dir {d}", file=sys.stderr)
            continue
        themes[t] = d

    # cross-check: black-full vs green-full PN.bin должны совпадать (факт 08.12.2026)
    cross = {"same": 0, "diff": 0, "examples": []}
    black_dir = themes.get("black")
    green_dir = themes.get("green")
    if black_dir and green_dir:
        for name in sorted(os.listdir(black_dir)):
            if not name.endswith(".PN.bin"):
                continue
            pb = os.path.join(black_dir, name)
            pg = os.path.join(green_dir, name)
            if not os.path.exists(pg):
                cross["diff"] += 1
                cross["examples"].append(f"green missing: {name}")
                continue
            if md5(pb) == md5(pg):
                cross["same"] += 1
            else:
                cross["diff"] += 1
                cross["examples"].append(f"md5 diff: {name}")

    report = {"cross_check": cross, "themes": {}}
    total_new = total_kept = total_bad = 0

    for theme, src_dir in themes.items():
        out_dir = os.path.join(args.out_root, theme)
        os.makedirs(out_dir, exist_ok=True)
        new = kept = bad = 0
        entries = []
        for name in sorted(os.listdir(src_dir)):
            if not name.endswith(".PN.bin"):
                continue
            src = os.path.join(src_dir, name)
            with open(src, "rb") as f:
                head = f.read(8)
            if head != PNG_SIG:
                bad += 1
                entries.append({"name": name, "status": "NOT_PNG", "md5": md5(src)})
                continue
            target_name = name[: -len(".PN.bin")] + ".PNG.png"
            dst = os.path.join(out_dir, target_name)
            s_md5 = md5(src)
            if os.path.exists(dst):
                if md5(dst) == s_md5:
                    kept += 1
                    entries.append({"name": target_name, "status": "kept", "md5": s_md5})
                    continue
                # существующий файл отличается — перекодировка запрещена, не трогаем
                bad += 1
                entries.append({"name": target_name, "status": "EXISTS_DIFFERENT", "md5": s_md5})
                continue
            shutil.copy2(src, dst)
            assert md5(dst) == s_md5  # md5-гейт: байты идентичны
            new += 1
            entries.append({"name": target_name, "status": "new", "md5": s_md5})
        report["themes"][theme] = {"new": new, "kept": kept, "bad": bad, "entries": entries}
        total_new += new
        total_kept += kept
        total_bad += bad
        print(f"[{theme}] new={new} kept={kept} bad={bad}")

    print(f"[cross] same={cross['same']} diff={cross['diff']}")
    if cross["examples"]:
        for e in cross["examples"][:5]:
            print("  " + e)

    if args.report:
        with open(args.report, "w", encoding="utf-8") as f:
            json.dump(report, f, ensure_ascii=False, indent=1)
        print(f"report -> {args.report}")

    print(f"TOTAL new={total_new} kept={total_kept} bad={total_bad}")
    return 0 if total_bad == 0 and cross["diff"] == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
