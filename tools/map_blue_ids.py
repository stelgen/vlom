#!/usr/bin/env python3
"""V10a fix: ehres.blue (номерные) -> blue-full (имена) по md5.

Вывод: tools/theme_id_map.json {"<blue-имя>": ["<blue-full имя>", ...]}.
"""
import hashlib, json, os
from collections import defaultdict

BLUE = "/home/ot/wmc-artifacts/ehres-extracted/ehres.blue"
FULL = "/home/ot/wmc-artifacts/ehres-extracted/blue-full"
OUT = os.path.join(os.path.dirname(__file__), "theme_id_map.json")


def md5(p):
    h = hashlib.md5()
    with open(p, "rb") as f:
        for c in iter(lambda: f.read(1 << 16), b""):
            h.update(c)
    return h.hexdigest()


full_by_md5 = defaultdict(list)
for n in sorted(os.listdir(FULL)):
    p = os.path.join(FULL, n)
    if os.path.isfile(p):
        full_by_md5[md5(p)].append(n)

mapping = {}
total = 0
for n in sorted(os.listdir(BLUE)):
    p = os.path.join(BLUE, n)
    if not os.path.isfile(p):
        continue
    total += 1
    hits = full_by_md5.get(md5(p))
    if hits:
        mapping[n] = hits

with open(OUT, "w") as f:
    json.dump(mapping, f, indent=1, sort_keys=True)
print(f"matched {len(mapping)}/{total} -> {OUT}")
