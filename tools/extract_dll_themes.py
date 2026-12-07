#!/usr/bin/env python3
"""V10b: извлечение именованных ресурсов из ehres.<theme>.dll (Win32 PE).

pefile: дерево DIRECTORY_ENTRY_RESOURCE: type(typeid) -> name(utf-16) -> lang -> data.
Выход: /home/ot/wmc-artifacts/ehres-extracted/<theme>-full/ в схеме имён blue-full:
  type<ID>_<NAME>.<ext>  (ext из хвоста имени: PNG->.png, JPG->.jpg, иначе .bin)
"""
import os
import pefile
import sys

SRC = "/home/ot/wmc-artifacts/wmc-project/Files/bin/ehres"
OUT_ROOT = "/home/ot/wmc-artifacts/ehres-extracted"

THEMES = ["black", "green"]


def ext_for(name: str) -> str:
    up = name.upper()
    if up.endswith(".PNG"):
        return ".png"
    if up.endswith(".JPG") or up.endswith(".JPEG"):
        return ".jpg"
    if up.endswith(".XML") or up.endswith(".MCML"):
        return ".mcml"
    if up.endswith(".TXT"):
        return ".txt"
    return ".bin"


def extract(theme: str) -> tuple[int, int]:
    dll = os.path.join(SRC, f"ehres.{theme}.dll")
    outdir = os.path.join(OUT_ROOT, f"{theme}-full")
    os.makedirs(outdir, exist_ok=True)
    pe = pefile.PE(dll, fast_load=False)
    saved = 0
    types = getattr(pe, "DIRECTORY_ENTRY_RESOURCE", [])
    for rtype in types.entries:
        tid = rtype.struct.Id if hasattr(rtype.struct, "Id") else 0
        for rname in getattr(rtype, "directory", {}).entries or []:
            try:
                if rname.name:
                    raw = rname.name.string
                    s = raw if isinstance(raw, str) else raw.decode("utf-16le", "ignore")
                    # pefile отдаёт юникод-имя через не-ascii str — вернуть байты и прочитать ascii
                    fixed = s.encode("utf-16-le", "ignore").decode("ascii", "ignore")
                    name = fixed if fixed.isascii() and fixed else s
                else:
                    name = f"#{rname.struct.Id}"
            except Exception:
                continue
            for lang in getattr(rname, "directory", {}).entries or []:
                data_rva = lang.data.struct.OffsetToData
                size = lang.data.struct.Size
                data = pe.get_memory_mapped_image()[data_rva : data_rva + size]
                fn = f"type{tid}_{name}{ext_for(name)}"
                with open(os.path.join(outdir, fn), "wb") as f:
                    f.write(bytes(data))
                saved += 1
                break  # только первый язык
    return saved, len(types.entries)


if __name__ == "__main__":
    for t in THEMES:
        saved, ntypes = extract(t)
        ql = sum(
            1
            for n in os.listdir(os.path.join(OUT_ROOT, f"{t}-full"))
            if "QUICKLINK" in n.upper()
        )
        print(f"{t}: saved={saved} res_types={ntypes} quicklink={ql}")
