#!/usr/bin/env python3
"""V10c: пакует скины black/green в assets/images/<theme>.

Источник: DLL-извлечённые black-full/green-full (extract_dll_themes.py).
Копируем файл X, если X входит в индекс приложения (assets/images/blue) —
так APK не раздувается посторонними ресурсами; байты — настоящая тема DLL
(~9% PNG отличаются от blue).
"""
import os
import shutil
import sys

ROOT = "/home/ot/wmc-artifacts/ehres-extracted"
ASSETS = os.path.join(os.path.dirname(__file__), "..", "app/src/main/assets/images")

BLUE_INDEX = set(os.listdir(os.path.join(ASSETS, "blue")))


def pack(theme: str) -> int:
    src = os.path.join(ROOT, f"{theme}-full")
    dst = os.path.join(ASSETS, theme)
    os.makedirs(dst, exist_ok=True)
    copied = 0
    for name in sorted(os.listdir(src)):
        if name not in BLUE_INDEX:
            continue
        shutil.copy2(os.path.join(src, name), os.path.join(dst, name))
        copied += 1
    return copied


if __name__ == "__main__":
    for t in ["black", "green"]:
        n = pack(t)
        print(f"{t}: copied {n} files -> app/src/main/assets/images/{t}")
    sys.exit(0)
