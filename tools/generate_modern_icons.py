#!/usr/bin/env python3
"""Generate the modern skin's icon drawables from Material Symbols Rounded.

Sources are the SVGs of Google's Material Symbols (rounded style), vendored in
tools/material-symbols/ as <symbol>-<variant>.svg, e.g. headphones-default.svg
(outlined) and headphones-fill1.svg (filled). They are downloaded from
fonts.gstatic.com when missing.

Each SVG uses a "0 -960 960 960" viewBox (the drawing sits in the negative-y
half). Android vectors have no viewport offset, so every absolute path
coordinate is translated into the 0..960 square here.

Output: smarttubetv/src/main/res/drawable/modern_ic_<name>[_filled].xml,
24dp, 960 viewport, white fill (tinted at the call site).

Add an icon: fetch its SVG (or let this script do it), add a row to ICONS,
run the script. The generated XML is committed; never edit it by hand.
"""

import re
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC_DIR = Path(__file__).resolve().parent / "material-symbols"
OUT_DIR = ROOT / "smarttubetv/src/main/res/drawable"
URL = "https://fonts.gstatic.com/s/i/short-term/release/materialsymbolsrounded/{symbol}/{variant}/48px.svg"

# (drawable name, symbol, filled). Not every file is named after its symbol:
# next_frame was drawn with keyboard_tab and video_links with video_library.
ICONS = [
    ("modern_ic_headphones", "headphones", False),
    ("modern_ic_headphones_filled", "headphones", True),
    ("modern_ic_schedule", "schedule", False),
    ("modern_ic_schedule_filled", "schedule", True),
    ("modern_ic_next_frame", "keyboard_tab", False),
    ("modern_ic_next_frame_filled", "keyboard_tab", True),
    ("modern_ic_timestamps", "toc", False),
    ("modern_ic_timestamps_filled", "toc", True),
    ("modern_ic_video_links", "video_library", False),
    ("modern_ic_video_links_filled", "video_library", True),
    ("modern_ic_play_arrow", "play_arrow", False),
    ("modern_ic_check_circle_filled", "check_circle", True),
    ("modern_ic_group", "group", False),
]


def fetch(symbol: str, variant: str) -> str:
    path = SRC_DIR / f"{symbol}-{variant}.svg"
    if not path.exists():
        path.parent.mkdir(parents=True, exist_ok=True)
        url = URL.format(symbol=symbol, variant=variant)
        print(f"download {url}")
        path.write_bytes(urllib.request.urlopen(url, timeout=30).read())
    return path.read_text()


def fmt(value: float) -> str:
    return str(int(value)) if value == int(value) else repr(round(value, 3))


def translate(path_data: str, dx: float, dy: float) -> str:
    """Shift absolute coordinates of an SVG path by (dx, dy); relative ones stay."""
    tokens = re.findall(r"[MLHVCSQTAZmlhvcsqtaz]|-?\d*\.?\d+(?:e-?\d+)?", path_data)
    out: list[str] = []
    i = 0
    cmd = ""
    # Before the first command the current point is the origin: a relative one is measured from it,
    # so its coordinates are shifted like absolute ones (a path starting with "m", e.g. check_circle,
    # would stay in the SVG's negative-y half otherwise).
    started = False

    def take(n: int) -> list[float]:
        nonlocal i
        values = [float(tokens[i + k]) for k in range(n)]
        i += n
        return values

    def shift(values: list[float], absolute: bool) -> list[float]:
        if not absolute:
            return values
        return [v + (dx if k % 2 == 0 else dy) for k, v in enumerate(values)]

    while i < len(tokens):
        if re.fullmatch(r"[A-Za-z]", tokens[i]):
            cmd = tokens[i]
            i += 1
            out.append(cmd)
            continue

        absolute = cmd.isupper()
        upper = cmd.upper()

        if upper in "ML":
            values = shift(take(2), absolute or not started)
        elif upper == "H":
            values = take(1)
            if absolute or not started:
                values[0] += dx
        elif upper == "V":
            values = take(1)
            if absolute or not started:
                values[0] += dy
        elif upper == "C":
            values = shift(take(6), absolute)
        elif upper in "SQ":
            values = shift(take(4) if upper == "S" else take(4), absolute)
        elif upper == "T":
            values = shift(take(2), absolute)
        elif upper == "A":
            values = take(7)
            if absolute:
                values[5] += dx
                values[6] += dy
        else:
            raise ValueError(f"unexpected token {tokens[i]!r} after {cmd!r} in {path_data!r}")

        started = True
        out.append(",".join(fmt(v) for v in values))
        if upper == "M":
            # Subsequent coordinate pairs of an M are implicit linetos.
            cmd = "L" if absolute else "l"

    # Segments are space-separated: fused digit groups ("100,100200,200") would
    # parse as one number.
    return " ".join(out)


def convert(svg: str) -> tuple[list[str], float, float]:
    if "transform=" in svg:
        # Not translated here: a silently untransformed icon would be wrong, not just different
        raise ValueError("the SVG has a transform; none is applied by this script")
    viewbox = re.search(r'viewBox="([-\d.\s]+)"', svg).group(1).split()
    min_x, min_y, width, height = (float(v) for v in viewbox)
    paths = re.findall(r'<path[^>]*\bd="([^"]+)"', svg)
    if not paths:
        raise ValueError("no path found")
    return [translate(p, -min_x, -min_y) for p in paths], width, height


def main() -> int:
    for name, symbol, filled in ICONS:
        variant = "fill1" if filled else "default"
        paths, width, height = convert(fetch(symbol, variant))
        suffix = " filled" if filled else ""
        header = (
            f"<!-- Material Symbols Rounded ({symbol}{suffix}), Apache License 2.0. "
            f"Generated by tools/generate_modern_icons.py from tools/material-symbols/{symbol}-{variant}.svg; "
            "do not edit by hand. -->\n"
        )
        body = "".join(
            f'  <path\n      android:fillColor="#FFFFFFFF"\n      android:pathData="{path}"/>\n' for path in paths
        )
        xml = (
            header
            + '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            + '    android:width="24dp"\n'
            + '    android:height="24dp"\n'
            + f'    android:viewportWidth="{fmt(width)}"\n'
            + f'    android:viewportHeight="{fmt(height)}">\n'
            + body
            + "</vector>\n"
        )
        out = OUT_DIR / f"{name}.xml"
        out.write_text(xml)
        print(f"{out.relative_to(ROOT)} ({len(paths)} path(s))")
    return 0


if __name__ == "__main__":
    sys.exit(main())
