#!/usr/bin/env python3
"""Subsets Material Symbols Outlined variable font to the codepoints in MaterialSymbol.kt.

Reads every `const val ... = '...'` inside `object MaterialSymbols` in
`app/src/main/java/net/ericclark/studiare/components/MaterialSymbol.kt`, subsets
`tools/fonts/material_symbols_outlined_full.ttf` while preserving all variable axes
(`FILL`, `wght`, `GRAD`, `opsz`), writes the compact font to
`app/src/main/assets/fonts/material_symbols_outlined.ttf`, and verifies that every
codepoint plus the `fvar`/`gvar` variable-font tables are present in the output.

Uses system `libharfbuzz-subset.so` via ctypes (zero pip dependencies), falling back
to `hb-subset` or `pyftsubset` if available.
"""

from __future__ import annotations

import ctypes
import os
import re
import shutil
import struct
import subprocess
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
SYMBOLS_KT = REPO_ROOT / "app/src/main/java/net/ericclark/studiare/components/MaterialSymbol.kt"
SOURCE_FONT = REPO_ROOT / "tools/fonts/material_symbols_outlined_full.ttf"
OUTPUT_FONT = REPO_ROOT / "app/src/main/assets/fonts/material_symbols_outlined.ttf"


def extract_codepoints(kt_path: Path) -> list[tuple[str, int]]:
    text = kt_path.read_text(encoding="utf-8")
    obj_match = re.search(r"object\s+MaterialSymbols\s*\{([^}]*)\}", text, re.DOTALL)
    if not obj_match:
        raise RuntimeError(f"Could not locate `object MaterialSymbols` in {kt_path}")
    body = obj_match.group(1)
    entries: list[tuple[str, int]] = []
    for m in re.finditer(r"const\s+val\s+(\w+)\s*=\s*'([^']+)'", body):
        name, literal = m.group(1), m.group(2)
        if literal.startswith("\\u"):
            cp = int(literal[2:], 16)
        elif len(literal) == 1:
            cp = ord(literal)
        else:
            raise ValueError(f"Unsupported Char literal for {name}: {literal!r}")
        entries.append((name, cp))
    if not entries:
        raise RuntimeError(f"No Char constants found in `object MaterialSymbols` ({kt_path})")
    return entries


def subset_with_libharfbuzz(source: Path, output: Path, codepoints: list[int]) -> bool:
    lib_pairs = [
        ("libharfbuzz.so.0", "libharfbuzz-subset.so.0"),
        ("libharfbuzz.so", "libharfbuzz-subset.so"),
        ("libharfbuzz.0.dylib", "libharfbuzz-subset.0.dylib"),
    ]
    hb = hb_sub = None
    for hb_name, sub_name in lib_pairs:
        try:
            hb = ctypes.CDLL(hb_name)
            hb_sub = ctypes.CDLL(sub_name)
            break
        except OSError:
            continue
    if hb is None or hb_sub is None:
        return False

    hb.hb_blob_create_from_file.argtypes = [ctypes.c_char_p]
    hb.hb_blob_create_from_file.restype = ctypes.c_void_p
    hb.hb_face_create.argtypes = [ctypes.c_void_p, ctypes.c_uint]
    hb.hb_face_create.restype = ctypes.c_void_p
    hb.hb_face_reference_blob.argtypes = [ctypes.c_void_p]
    hb.hb_face_reference_blob.restype = ctypes.c_void_p
    hb.hb_blob_get_data.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_uint)]
    hb.hb_blob_get_data.restype = ctypes.c_void_p
    hb.hb_blob_destroy.argtypes = [ctypes.c_void_p]
    hb.hb_face_destroy.argtypes = [ctypes.c_void_p]
    hb.hb_set_add.argtypes = [ctypes.c_void_p, ctypes.c_uint32]

    hb_sub.hb_subset_input_create_or_fail.restype = ctypes.c_void_p
    hb_sub.hb_subset_input_unicode_set.argtypes = [ctypes.c_void_p]
    hb_sub.hb_subset_input_unicode_set.restype = ctypes.c_void_p
    hb_sub.hb_subset_or_fail.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
    hb_sub.hb_subset_or_fail.restype = ctypes.c_void_p
    hb_sub.hb_subset_input_destroy.argtypes = [ctypes.c_void_p]

    blob = hb.hb_blob_create_from_file(os.fsencode(source))
    if not blob:
        raise RuntimeError(f"HarfBuzz failed to open {source}")
    face = hb.hb_face_create(blob, 0)
    inp = hb_sub.hb_subset_input_create_or_fail()
    try:
        uset = hb_sub.hb_subset_input_unicode_set(inp)
        for cp in codepoints:
            hb.hb_set_add(uset, cp)
        out_face = hb_sub.hb_subset_or_fail(face, inp)
        if not out_face:
            raise RuntimeError("hb_subset_or_fail returned NULL")
        try:
            out_blob = hb.hb_face_reference_blob(out_face)
            try:
                length = ctypes.c_uint(0)
                ptr = hb.hb_blob_get_data(out_blob, ctypes.byref(length))
                data = ctypes.string_at(ptr, length.value)
            finally:
                hb.hb_blob_destroy(out_blob)
        finally:
            hb.hb_face_destroy(out_face)
    finally:
        hb_sub.hb_subset_input_destroy(inp)
        hb.hb_face_destroy(face)
        hb.hb_blob_destroy(blob)

    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_bytes(data)
    return True


def subset_with_cli(source: Path, output: Path, codepoints: list[int]) -> bool:
    unicodes = ",".join(f"U+{cp:04X}" for cp in sorted(set(codepoints)))
    output.parent.mkdir(parents=True, exist_ok=True)

    hb_subset_bin = shutil.which("hb-subset")
    if hb_subset_bin:
        subprocess.run(
            [hb_subset_bin, str(source), f"--unicodes={unicodes}", f"--output-file={output}"],
            check=True,
        )
        return True

    pyftsubset_bin = shutil.which("pyftsubset")
    if pyftsubset_bin:
        subprocess.run(
            [
                pyftsubset_bin,
                str(source),
                f"--unicodes={unicodes}",
                f"--output-file={output}",
                "--layout-features=*",
            ],
            check=True,
        )
        return True

    return False


def verify_subset(font_path: Path, entries: list[tuple[str, int]]) -> None:
    data = font_path.read_bytes()
    num_tables = struct.unpack(">H", data[4:6])[0]
    tables: dict[str, tuple[int, int]] = {}
    for i in range(num_tables):
        off = 12 + i * 16
        tag = data[off : off + 4].decode("latin1")
        _, offset, length = struct.unpack(">III", data[off + 4 : off + 16])
        tables[tag] = (offset, length)

    for required in ("cmap", "fvar", "gvar"):
        if required not in tables:
            raise RuntimeError(f"Subsetted font is missing required table `{required}`")

    cmap_off, _ = tables["cmap"]
    num_sub = struct.unpack(">H", data[cmap_off + 2 : cmap_off + 4])[0]
    found: set[int] = set()
    for i in range(num_sub):
        _, _, sub_off = struct.unpack(">HHI", data[cmap_off + 4 + i * 8 : cmap_off + 12 + i * 8])
        so = cmap_off + sub_off
        fmt = struct.unpack(">H", data[so : so + 2])[0]
        if fmt == 12:
            n_groups = struct.unpack(">I", data[so + 12 : so + 16])[0]
            for g in range(n_groups):
                sc, ec, _ = struct.unpack(">III", data[so + 16 + g * 12 : so + 28 + g * 12])
                found.update(range(sc, ec + 1))
        elif fmt == 4:
            seg_cnt = struct.unpack(">H", data[so + 6 : so + 8])[0] // 2
            end_codes = struct.unpack(f">{seg_cnt}H", data[so + 14 : so + 14 + seg_cnt * 2])
            start_codes = struct.unpack(
                f">{seg_cnt}H",
                data[so + 16 + seg_cnt * 2 : so + 16 + seg_cnt * 4],
            )
            for s, e in zip(start_codes, end_codes):
                if s != 0xFFFF:
                    found.update(range(s, e + 1))

    missing = [f"{name} (U+{cp:04X})" for name, cp in entries if cp not in found]
    if missing:
        raise RuntimeError(f"Subsetted font is missing codepoints: {', '.join(missing)}")


def main() -> int:
    if not SOURCE_FONT.exists():
        print(f"ERROR: Full source font not found at {SOURCE_FONT}", file=sys.stderr)
        return 1

    entries = extract_codepoints(SYMBOLS_KT)
    codepoints = [cp for _, cp in entries]

    ok = subset_with_libharfbuzz(SOURCE_FONT, OUTPUT_FONT, codepoints) or subset_with_cli(
        SOURCE_FONT, OUTPUT_FONT, codepoints
    )
    if not ok:
        print(
            "ERROR: No font subsetter found. Install harfbuzz (libharfbuzz-subset / hb-subset) or fonttools (pyftsubset).",
            file=sys.stderr,
        )
        return 1

    verify_subset(OUTPUT_FONT, entries)

    src_size = SOURCE_FONT.stat().st_size
    out_size = OUTPUT_FONT.stat().st_size
    pct = (1.0 - out_size / src_size) * 100.0 if src_size else 0.0
    print(
        f"Subsetted {len(entries)} Material Symbols: "
        f"{src_size:,} -> {out_size:,} bytes ({pct:.2f}% reduction) -> {OUTPUT_FONT}"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
