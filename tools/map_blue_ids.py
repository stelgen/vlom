#!/usr/bin/env python3
"""V10a: derive resource ID -> semantic NAME mapping for black/green themes.

md5-hashes every file in ehres.blue (raw numbered) and blue-full (semantic
names type<ID>_<variant>.ext), then matches blue-full files to ehres.blue files
by md5 (preferred) with file-size fallback. Writes tools/theme_id_map.json:

  {"<id>_<variant>": ["<blue-full filename>", ...]}

for every match, plus a summary line: matched/total.
"""
import hashlib
import json
import os
import re
import sys
from collections import defaultdict

FILE_RE = re.compile(r"^type(\d+)_(.+)\.(bin|jpg|png|mcml|wav)$")


def md5(path):
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def scan_dir(d):
    """Return ({md5: [filename]}, {size: [filename]}) for all files in d."""
    by_md5 = defaultdict(list)
    by_size = defaultdict(list)
    if not os.path.isdir(d):
        return by_md5, by_size
    for name in sorted(os.listdir(d)):
        p = os.path.join(d, name)
        if os.path.isfile(p):
            by_md5[md5(p)].append(name)
            by_size[os.path.getsize(p)].append(name)
    return by_md5, by_size


def main():
    base = "/home/ot/wmc-artifacts/ehres-extracted"
    ehres_blue = os.path.join(base, "ehres.blue")
    blue_full = os.path.join(base, "blue-full")

    ehres_by_md5, ehres_by_size = scan_dir(ehres_blue)
    full_files = []
    if os.path.isdir(blue_full):
        for name in sorted(os.listdir(blue_full)):
            p = os.path.join(blue_full, name)
            if os.path.isfile(p):
                full_files.append((name, p))

    result = {}
    matched = 0
    total = len(full_files)
    for name, path in full_files:
        m = FILE_RE.match(name)
        if not m:
            continue
        key = f"{m.group(1)}_{m.group(2)}"
        size = os.path.getsize(path)

        matches = []
        file_md5 = md5(path)
        if file_md5 in ehres_by_md5:
            matches = ehres_by_md5[file_md5]
        elif size in ehres_by_size:
            # size fallback
            matches = ehres_by_size[size]

        if matches:
            result[key] = matches
            matched += 1

    out_path = os.path.join(
        os.path.dirname(os.path.abspath(__file__)), "theme_id_map.json"
    )
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(result, f, ensure_ascii=False, indent=2)
    print(f"matched={matched} total={total}")
    print(f"wrote {out_path}")


if __name__ == "__main__":
    main()
