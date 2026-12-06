#!/usr/bin/env python3
"""
tools/convert_bins.py — декодирует ресурсы .bin из ehres.dll (черная/зеленая темы)
в PNG для ресурсов скинов VLOM (assets/images/<theme>/).

Среда: python3 + только стандартная библиотека (PIL не требуется и в контейнере отсутствует).
Запуск:  python3 tools/convert_bins.py <src_dir> <out_dir> [--report <json>]

Форматы .bin, встреченные в wmc-src/ehres.black / ehres.green:
  * тип 3 (имя 3_*.bin) — растровое изображение, заголовок по скелету
    Windows BITMAPINFOHEADER (biSize = 0x28 = 40 байт), НО не соответствует
    стандартному BMP: бих хранимых полей (biCompression == biBitCount,
    biSizeImage не совпадает с реальным размером пикселей). Декодируется
    надёжно только подмножество 1bpp, где размер файла совпадает со стандартным
    BMP-макетом (40-заголовок + цветовая таблица + строки пикселей, выровненные
    по 4 байта). Остальные (4/8/32bpp) — формат нераспознан, документированы в
    отчёте, не декодируются (не угадываем).
  * 10_None.bin — RIFF/WAVE аудио (не изображение).
  * 14_*.bin, 14_None.bin — магические байты 00 00 01 00, неизвестная структура,
    малые файлы (118–188 байт) — нераспознано.
  * 16_1.bin — ресурс строки в UTF-16LE — не изображение.
  * 23_None.bin — MCML/XML — не изображение.
  * None_1.bin — сигнатура cd fe cd fe f0 00 00 00 — нераспознано.

Важное наблюдение: файлы ehres.black и ehres.green идентичны побайтно (все 155),
поэтому чёрная и зелёная тема получают одни и те mismos PNG. Различие тем — только
в палитре (ThemeManager), а не в скинах.
"""

import argparse
import json
import os
import struct
import sys
import zlib
import binascii

PNG_SIG = b"\x89PNG\r\n\x1a\n"

# --- PNG writer (stdlib) -----------------------------------------------------

def _crc32(data: bytes) -> int:
    return binascii.crc32(data) & 0xFFFFFFFF

def _chunk(kind: bytes, payload: bytes) -> bytes:
    return (
        struct.pack(">I", len(payload)) +
        kind +
        payload +
        struct.pack(">I", _crc32(kind + payload) & 0xFFFFFFFF)
    )

def encode_png_rgb(width: int, height: int, rows: list) -> bytes:
    """rows: список из height строк, каждая — bytes длины width*3 (RGB)."""
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    scanlines = bytearray()
    for row in rows:
        scanlines.append(0)  # filter type 0 (None)
        scanlines.extend(row)
    idat = zlib.compress(bytes(scanlines), 6)
    return (
        PNG_SIG +
        _chunk(b"IHDR", ihdr) +
        _chunk(b"IDAT", idat) +
        _chunk(b"IEND", b"")
    )


# --- BMP-like header parsing -------------------------------------------------

def parse_dib_header(data: bytes):
    if len(data) < 40:
        return None
    bi_size, bi_width, bi_height = struct.unpack_from("<III", data, 0)
    bi_planes, bi_bitcount = struct.unpack_from("<HH", data, 12)
    bi_compression = struct.unpack_from("<I", data, 16)[0]
    bi_size_image = struct.unpack_from("<I", data, 20)[0]
    bi_clr_used = struct.unpack_from("<I", data, 32)[0]
    bi_clr_important = struct.unpack_from("<I", data, 36)[0]
    return {
        "bi_size": bi_size,
        "width": bi_width,
        "height": bi_height,
        "planes": bi_planes,
        "bitcount": bi_bitcount,
        "compression": bi_compression,
        "size_image": bi_size_image,
        "clr_used": bi_clr_used,
        "clr_important": bi_clr_important,
    }


def standard_bmp_size(h: dict) -> int:
    """Ожидаемый размер файла для стандартного (некастомного) BMP."""
    bpp = h["bitcount"]
    if bpp < 16:
        clr_used = h["clr_used"] if h["clr_used"] else (1 << bpp)
        color_table = clr_used * 4
    else:
        color_table = 0
    row = ((h["width"] * bpp + 31) // 32) * 4
    pixels = row * h["height"]
    return 40 + color_table + pixels


def decode_1bpp(data: bytes, h: dict):
    """Декодирует 1bpp BMP (цветовая таблица 2 записи, строки выровнены по 4 байта)."""
    width, height = h["width"], h["height"]
    row_stride = ((width * 1 + 31) // 32) * 4
    # цветовая таблица: 2 RGBQUAD по 4 байта начиная со смещения 40
    ct = data[40:48]
    def rgba(off: int):
        b = ct[off]
        g = ct[off + 1]
        r = ct[off + 2]
        return (r, g, b)
    c0 = rgba(0)
    c1 = rgba(4)
    rows = []
    pixels = data[48:]
    for y in range(height):
        row_start = y * row_stride
        row_bytes = pixels[row_start:row_start + row_stride]
        rgb = bytearray()
        for byte in row_bytes:
            for bit in range(7, -1, -1):  # MSBfirst
                idx = (byte >> bit) & 1
                color = c1 if idx else c0
                rgb.extend(color)
        rows.append(bytes(rgb))
    return rows


def decode_bin(data: bytes):
    """
    Пытается декодировать .bin в PNG.
    Возвращает (width, height, rows_RGB) или None, если формат нераспознан /
    недекодируемый.
    """
    if len(data) < 4:
        return None
    magic = data[:4]

    # RIFF/WAVE аудио
    if magic == b"RIFF":
        return None  # аудио, не изображение
    # MCML/XML
    if magic == b"<Mcm":
        return None
    # None-сигнатура / строковый ресурс / прочее
    if magic == b"\xcd\xfe\xcd\xfe" or magic[:2] == b"\\\x04":
        return None

    # Растровое изображение по скелету DIB (би type 3)
    if magic == b"(\x00\x00\x00":
        h = parse_dib_header(data)
        if h is None or h["bi_size"] != 40:
            return None
        # Надёжно декодируем только 1bpp, когда размер совпадает со стандартным BMP.
        if h["bitcount"] == 1:
            expected = standard_bmp_size(h)
            if expected != len(data):
                return None
            rows = decode_1bpp(data, h)
            return h["width"], h["height"], rows
        # 4/8/32bpp: макет не соответствует BMP (biSizeImage/размер файла не сходятся),
        # не угадываем — отдаём None, структуру документируем в отчёте.
        return None

    return None


# --- main --------------------------------------------------------------------

def convert(src_dir: str, out_dir: str, report_path: str = None):
    os.makedirs(out_dir, exist_ok=True)
    results = []
    converted = 0
    skipped = 0

    names = sorted(f for f in os.listdir(src_dir) if f.endswith(".bin"))
    for name in names:
        src_path = os.path.join(src_dir, name)
        data = open(src_path, "rb").read()
        stem = name[:-4]
        out_name = stem + ".png"
        out_path = os.path.join(out_dir, out_name)

        entry = {"file": name, "size": len(data), "out": out_name, "status": None, "reason": None}

        decoded = decode_bin(data)
        if decoded is not None:
            width, height, rows = decoded
            try:
                png = encode_png_rgb(width, height, rows)
                with open(out_path, "wb") as f:
                    f.write(png)
                converted += 1
                entry["status"] = "converted"
                entry["width"] = width
                entry["height"] = height
            except Exception as exc:  # noqa: BLE001
                skipped += 1
                entry["status"] = "error"
                entry["reason"] = str(exc)
        else:
            skipped += 1
            entry["status"] = "skipped"
            entry["reason"] = "format_unrecognized_or_not_image"
            entry["magic"] = data[:4].hex()
            if len(data) >= 40:
                h = parse_dib_header(data)
                if h and h["bi_size"] == 40:
                    entry["dib"] = h
                    entry["expected_standard_bmp_size"] = standard_bmp_size(h)
        results.append(entry)

    report = {
        "src_dir": src_dir,
        "out_dir": out_dir,
        "total": len(names),
        "converted": converted,
        "skipped": skipped,
        "files": results,
    }
    if report_path:
        with open(report_path, "w", encoding="utf-8") as f:
            json.dump(report, f, ensure_ascii=False, indent=2)
    print(json.dumps({"converted": converted, "skipped": skipped, "total": len(names)}, ensure_ascii=False))
    return report


def main(argv=None):
    ap = argparse.ArgumentParser(description="Декодирует .bin ресурсы ehres в PNG.")
    ap.add_argument("src_dir", help="папка с .bin (ehres.black или ehres.green)")
    ap.add_argument("out_dir", help="куда писать PNG (assets/images/<theme>/)")
    ap.add_argument("--report", help="путь к JSON-отчёту конвертации")
    args = ap.parse_args(argv)
    convert(args.src_dir, args.out_dir, args.report)
    return 0


if __name__ == "__main__":
    sys.exit(main())
