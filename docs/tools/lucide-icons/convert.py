#!/usr/bin/env python3
"""Generates Actua's bundled Lucide icon subset from a pinned lucide-static release.

Usage (from the repository root):

    python3 -I docs/tools/lucide-icons/convert.py           # write the generated files
    python3 -I docs/tools/lucide-icons/convert.py --check   # fail if they differ from the output

Add `--tarball PATH` to read an already downloaded copy of the tarball instead (for example one
fetched with curl where Python has no CA certificates); its checksum is verified all the same.

It downloads the pinned lucide-static tarball from the npm registry, checks its sha512, and reads
`icon-nodes.json` and `tags.json` from it in memory (nothing is extracted or executed). For every
name in `icons.txt` it writes a vector drawable to app/src/main/res/drawable/lucide_<name>.xml, and
it writes the Kotlin registry the picker uses. Drawables for names no longer listed are removed.
The output depends only on the pinned release and icons.txt, so running it twice gives the same files.
"""

import base64
import hashlib
import io
import json
import re
import sys
import tarfile
import urllib.request
from pathlib import Path

LUCIDE_VERSION = "1.83.0"
TARBALL_URL = f"https://registry.npmjs.org/lucide-static/-/lucide-static-{LUCIDE_VERSION}.tgz"
TARBALL_SHA512 = "GOJktV2eBckh8MAHAOajiW+DErsADmQrGHNoyT57Un6F/Xrq2MP3IwIhgIUHaekyCtKNawJjSCXMI5ND3yRxbQ=="
KEYWORDS_PER_ICON = 8

ROOT = Path(__file__).resolve().parents[3]
ICON_LIST = Path(__file__).resolve().parent / "icons.txt"
DRAWABLE_DIR = ROOT / "app/src/main/res/drawable"
REGISTRY = ROOT / "app/src/main/java/com/azimulkabir/actua/ui/components/LucideIconSet.kt"

PARAMS = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "S": 4, "Q": 4, "T": 2, "A": 7, "Z": 0}
NUMBER = re.compile(r"[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?")


def read_package(tarball):
    if tarball:
        data = Path(tarball).read_bytes()
    else:
        with urllib.request.urlopen(TARBALL_URL, timeout=60) as response:
            data = response.read()
    digest = base64.b64encode(hashlib.sha512(data).digest()).decode()
    if digest != TARBALL_SHA512:
        sys.exit(f"lucide-static {LUCIDE_VERSION} checksum mismatch: {digest}")
    with tarfile.open(fileobj=io.BytesIO(data), mode="r:gz") as archive:
        def member(name):
            return json.load(archive.extractfile(f"package/{name}"))
        return member("icon-nodes.json"), member("tags.json")


def icon_names():
    names = []
    for line in ICON_LIST.read_text(encoding="utf-8").splitlines():
        name = line.split("#", 1)[0].strip()
        if not name:
            continue
        if not re.fullmatch(r"[a-z0-9]+(?:-[a-z0-9]+)*", name):
            sys.exit(f"invalid icon name: {name!r}")
        if name in names:
            sys.exit(f"duplicate icon name: {name}")
        names.append(name)
    return names


def normalize_path(d):
    """Re-emits SVG path data with explicit separators, so compact arc flags such as `0 01-2 2` parse the same everywhere."""
    out, i, command = [], 0, None
    while True:
        while i < len(d) and d[i] in " ,\t\n\r":
            i += 1
        if i >= len(d):
            break
        if d[i].isalpha():
            command = d[i]
            if command.upper() not in PARAMS:
                sys.exit(f"unsupported path command {command!r} in {d!r}")
            i += 1
            out.append(command)
            if command.upper() == "Z":
                continue
        elif command is None or command.upper() == "Z":
            sys.exit(f"path data without a command: {d!r}")
        values = []
        for index in range(PARAMS[command.upper()]):
            while i < len(d) and d[i] in " ,\t\n\r":
                i += 1
            if command.upper() == "A" and index in (3, 4):
                if i >= len(d) or d[i] not in "01":
                    sys.exit(f"bad arc flag in {d!r}")
                values.append(d[i])
                i += 1
                continue
            match = NUMBER.match(d, i)
            if not match:
                sys.exit(f"expected a number at {i} in {d!r}")
            values.append(number(float(match.group())))
            i = match.end()
        out.append(" ".join(values))
    return " ".join(out)


def number(value):
    text = f"{value:.4f}".rstrip("0").rstrip(".")
    return "0" if text in ("-0", "") else text


def ellipse(cx, cy, rx, ry):
    return (f"M{number(cx - rx)} {number(cy)} A{number(rx)} {number(ry)} 0 1 0 {number(cx + rx)} {number(cy)} "
            f"A{number(rx)} {number(ry)} 0 1 0 {number(cx - rx)} {number(cy)} Z")


def rect(attrs):
    x, y = float(attrs.get("x", 0)), float(attrs.get("y", 0))
    w, h = float(attrs["width"]), float(attrs["height"])
    rx, ry = attrs.get("rx"), attrs.get("ry")
    rx = float(rx if rx is not None else ry if ry is not None else 0)
    ry = float(ry if ry is not None else rx)
    rx, ry = min(rx, w / 2), min(ry, h / 2)
    if rx == 0 or ry == 0:
        return f"M{number(x)} {number(y)} H{number(x + w)} V{number(y + h)} H{number(x)} Z"
    a = f"A{number(rx)} {number(ry)} 0 0 1"
    return (f"M{number(x + rx)} {number(y)} H{number(x + w - rx)} {a} {number(x + w)} {number(y + ry)} "
            f"V{number(y + h - ry)} {a} {number(x + w - rx)} {number(y + h)} H{number(x + rx)} "
            f"{a} {number(x)} {number(y + h - ry)} V{number(y + ry)} {a} {number(x + rx)} {number(y)} Z")


def points(value, close):
    coords = [number(float(v)) for v in NUMBER.findall(value)]
    pairs = [f"{coords[i]} {coords[i + 1]}" for i in range(0, len(coords), 2)]
    return "M" + " L".join(pairs) + (" Z" if close else "")


def shape_path(tag, attrs):
    if tag == "path":
        return normalize_path(attrs["d"])
    if tag == "circle":
        r = float(attrs["r"])
        return ellipse(float(attrs["cx"]), float(attrs["cy"]), r, r)
    if tag == "ellipse":
        return ellipse(float(attrs["cx"]), float(attrs["cy"]), float(attrs["rx"]), float(attrs["ry"]))
    if tag == "rect":
        return rect(attrs)
    if tag == "line":
        return f"M{number(float(attrs['x1']))} {number(float(attrs['y1']))} L{number(float(attrs['x2']))} {number(float(attrs['y2']))}"
    if tag in ("polyline", "polygon"):
        return points(attrs["points"], close=tag == "polygon")
    sys.exit(f"unsupported element {tag!r}")


def drawable(name, nodes):
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        f"<!-- Lucide \"{name}\" from lucide-static {LUCIDE_VERSION} (ISC, see NOTICE.md). -->",
        "<!-- Generated by docs/tools/lucide-icons/convert.py. Do not edit. -->",
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    android:width="24dp"',
        '    android:height="24dp"',
        '    android:viewportWidth="24"',
        '    android:viewportHeight="24">',
    ]
    for tag, attrs in nodes:
        fill = attrs.get("fill")
        if fill not in (None, "none", "currentColor"):
            sys.exit(f"{name}: unsupported fill {fill!r}")
        lines.append(f'    <path')
        lines.append(f'        android:pathData="{shape_path(tag, attrs)}"')
        if fill == "currentColor":
            lines.append('        android:fillColor="#FF000000"')
        lines.append('        android:strokeColor="#FF000000"')
        lines.append('        android:strokeWidth="2"')
        lines.append('        android:strokeLineCap="round"')
        lines.append('        android:strokeLineJoin="round" />')
    lines.append("</vector>")
    return "\n".join(lines) + "\n"


def resource(name):
    return "lucide_" + name.replace("-", "_")


def kotlin_string(value):
    return '"' + value.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def registry(names, tags):
    entries = []
    for name in names:
        keywords = []
        for tag in tags.get(name, []):
            tag = tag.strip().lower()
            if tag and tag not in keywords:
                keywords.append(tag)
        keywords = keywords[:KEYWORDS_PER_ICON]
        entries.append(f"    LucideIcon({kotlin_string(name)}, R.drawable.{resource(name)}, "
                       f"{kotlin_string(' '.join(keywords))}),")
    return "\n".join([
        f"// Generated by docs/tools/lucide-icons/convert.py from lucide-static {LUCIDE_VERSION}. Do not edit.",
        "package com.azimulkabir.actua.ui.components",
        "",
        "import com.azimulkabir.actua.R",
        "",
        "/** The bundled Lucide icons in picker order, with a few search keywords from Lucide's tags. */",
        "internal val lucideIcons: List<LucideIcon> = listOf(",
        *entries,
        ")",
        "",
    ])


def main():
    args = sys.argv[1:]
    check = "--check" in args
    tarball = args[args.index("--tarball") + 1] if "--tarball" in args else None
    names = icon_names()
    nodes, tags = read_package(tarball)
    missing = [name for name in names if name not in nodes]
    if missing:
        sys.exit(f"not in lucide-static {LUCIDE_VERSION}: {', '.join(missing)}")
    expected = {DRAWABLE_DIR / f"{resource(name)}.xml": drawable(name, nodes[name]) for name in names}
    expected[REGISTRY] = registry(names, tags)
    stale = sorted(set(DRAWABLE_DIR.glob("lucide_*.xml")) - set(expected))
    changed = [path for path, text in expected.items()
               if not path.exists() or path.read_text(encoding="utf-8") != text]
    if check:
        if changed or stale:
            for path in changed + stale:
                print(f"out of date: {path.relative_to(ROOT)}")
            sys.exit(1)
        print(f"{len(names)} Lucide icons up to date")
        return
    for path in stale:
        path.unlink()
    for path in changed:
        path.write_text(expected[path], encoding="utf-8")
    print(f"{len(names)} Lucide icons: {len(changed)} written, {len(stale)} removed")


if __name__ == "__main__":
    main()
