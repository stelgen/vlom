#!/usr/bin/env python3
"""V9: build a resource inventory manifest for theme skins.

Scans ehres.black / ehres.green theme dirs, parses filenames matching
^(\\d+)_(\\d+|None)\\.(bin|jpg|png)$, groups by id, and writes
tools/theme_inventory.json.
"""
import json
import os
import re
import sys
from collections import defaultdict

FILE_RE = re.compile(r"^(\d+)_(\d+|None)\.(bin|jpg|png)$")


def scan_theme(theme_dir):
    """Return (total_files, ids_list, png_ids_count)."""
    ids = defaultdict(list)
    by_type = defaultdict(int)
    total = 0
    if os.path.isdir(theme_dir):
        for name in sorted(os.listdir(theme_dir)):
            m = FILE_RE.match(name)
            if not m:
                continue
            resource_id, variant, ext = m.group(1), m.group(2), m.group(3)
            fpath = os.path.join(theme_dir, name)
            size = os.path.getsize(fpath)
            ids[resource_id].append(
                {"variant": variant, "ext": ext, "size": size}
            )
            by_type[ext] += 1
            total += 1

    ids_out = []
    png_ids = 0
    for resource_id in sorted(ids.keys(), key=int):
        files = ids[resource_id]
        has_png = any(f["ext"] == "png" for f in files)
        has_jpg = any(f["ext"] == "jpg" for f in files)
        if has_png:
            png_ids += 1
        ids_out.append(
            {"id": resource_id, "files": files, "has_png": has_png, "has_jpg": has_jpg}
        )

    return total, by_type, ids_out, png_ids


def main():
    base = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
        os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "wmc-src"
    )
    result = {}
    for theme in ("ehres.black", "ehres.green"):
        theme_dir = os.path.join(base, theme)
        total, by_type, ids_out, png_ids = scan_theme(theme_dir)
        result[theme] = {
            "total_files": total,
            "by_type": dict(by_type),
            "ids": ids_out,
        }
        print(f"{theme}: total={total} png_ids={png_ids}")

    out_path = os.path.join(
        os.path.dirname(os.path.abspath(__file__)), "theme_inventory.json"
    )
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(result, f, ensure_ascii=False, indent=2)
    print(f"wrote {out_path}")


if __name__ == "__main__":
    main()
