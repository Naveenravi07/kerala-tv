#!/usr/bin/env python3
"""Build the app's compact catalog from the four source JSON files in data/.

Run from anywhere:  python3 tools/build_catalog.py

Source (large, kept untouched):
  data/channel_list.json  - the channels the app must show
  data/data.json          - channel metadata (names, websites, ...)
  data/logos.json         - candidate channel logos
  data/streams.json       - candidate IPTV streams

Output:
  app/src/main/assets/catalog.json
  app/src/main/res/drawable-nodpi/logo_<n>.png
  app/src/main/res/drawable-nodpi/banner.png
  app/src/main/res/mipmap-*/ic_launcher.png
"""

from __future__ import annotations

import io
import json
import re
import urllib.request
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "data"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
RES = ROOT / "app" / "src" / "main" / "res"

UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/124 Safari/537.36"
FONT_BOLD = "/usr/share/fonts/liberation/LiberationSans-Bold.ttf"
FONT_REGULAR = "/usr/share/fonts/liberation/LiberationSans-Regular.ttf"

QUALITY_RANK = {"4k": 5, "2160p": 5, "1080p": 4, "720p": 3, "576p": 2, "540p": 2, "396p": 1, "240p": 0}
BAD_LABELS = ("geo-blocked", "not 24/7", "requires subscription", "requires login")
MAX_STREAMS = 5


def load(name: str):
    with (DATA / name).open(encoding="utf-8") as f:
        return json.load(f)


def pretty_name(channel_id: str) -> str:
    stem = re.sub(r"\.[a-z]{2}$", "", channel_id, flags=re.I)
    stem = re.sub(r"(?<=[a-z0-9])(?=[A-Z])", " ", stem)
    return stem.replace(".", " ").strip().title()


def stream_score(stream: dict) -> int:
    labels = [str(x).lower() for x in (stream.get("labels") or [])]
    score = QUALITY_RANK.get(str(stream.get("quality") or "").lower(), 2) * 10
    if any(bad in label for label in labels for bad in BAD_LABELS):
        score -= 40
    if str(stream.get("url") or "").startswith("https://"):
        score += 5
    if stream.get("user_agent") or stream.get("referrer"):
        score -= 2  # custom headers are more fragile
    return score


def logo_score(logo: dict) -> int:
    url = str(logo.get("url") or "")
    fmt = str(logo.get("format") or "").upper()
    width = int(logo.get("width") or 0)
    height = int(logo.get("height") or 0)
    ratio = width / height if height else 0
    score = 0
    if logo.get("in_use"):
        score += 4
    if fmt == "PNG":
        score += 3
    elif fmt in ("JPEG", "WEBP"):
        score += 1
    else:
        score -= 10  # SVG cannot be decoded by the app
    if 0.9 <= ratio <= 4.0:
        score += 3
    if 150 <= width <= 1000:
        score += 2
    if "hotstar.com" in url or "ltsk-cdn" in url:
        score -= 3  # usually promotional artwork, not a clean logo
    if "tmsimg.com" in url:
        score -= 2  # usually padded TV-guide artwork
    if logo.get("feed"):
        score -= 2
    return score


def fetch_image(url: str) -> Image.Image | None:
    try:
        request = urllib.request.Request(url, headers={"User-Agent": UA, "Accept": "image/*,*/*"})
        with urllib.request.urlopen(request, timeout=12) as response:
            raw = response.read(3_000_000)
        image = Image.open(io.BytesIO(raw))
        image.load()
        return image.convert("RGBA")
    except Exception as exc:  # logo CDNs are unreliable; try the next candidate
        print(f"    ! logo fetch failed: {type(exc).__name__}: {exc}")
        return None


def logo_asset(image: Image.Image, path: Path) -> bool:
    """Fit a logo on a transparent 320x180 canvas so all cards look uniform."""
    image.thumbnail((296, 150), Image.Resampling.LANCZOS)
    canvas = Image.new("RGBA", (320, 180), (255, 255, 255, 0))
    x = (canvas.width - image.width) // 2
    y = (canvas.height - image.height) // 2
    canvas.alpha_composite(image, (x, y))
    try:
        canvas.save(path, optimize=True)
        return True
    except Exception as exc:
        print(f"    ! logo save failed: {exc}")
        return False


def make_banner(path: Path) -> None:
    image = Image.new("RGB", (320, 180), (11, 15, 20))
    draw = ImageDraw.Draw(image)
    draw.rectangle((4, 4, 315, 175), outline=(255, 213, 74), width=4)
    draw.rounded_rectangle((28, 46, 292, 112), radius=10, fill=(26, 34, 44))
    title = ImageFont.truetype(FONT_BOLD, 34)
    sub = ImageFont.truetype(FONT_REGULAR, 17)
    draw.text((160, 78), "Kerala TV", font=title, fill=(255, 255, 255), anchor="mm")
    draw.text((160, 142), "Live channels, made simple", font=sub, fill=(255, 213, 74), anchor="mm")
    image.save(path)


def make_icon(path: Path, size: int) -> None:
    image = Image.new("RGBA", (size, size), (11, 15, 20, 255))
    draw = ImageDraw.Draw(image)
    s = size / 512
    draw.rounded_rectangle((64 * s, 150 * s, 448 * s, 370 * s), radius=28 * s,
                           fill=(255, 213, 74, 255))
    draw.rectangle((104 * s, 190 * s, 408 * s, 330 * s), fill=(11, 15, 20, 255))
    draw.line((356 * s, 120 * s, 408 * s, 120 * s), fill=(255, 255, 255, 255), width=max(1, int(22 * s)))
    draw.line((382 * s, 94 * s, 382 * s, 146 * s), fill=(255, 255, 255, 255), width=max(1, int(22 * s)))
    image.convert("RGB").save(path)


def main() -> None:
    playlist = load("channel_list.json")
    data_by_id = {c["id"]: c for c in load("data.json")}
    logos_by_id: dict[str, list] = {}
    for logo in load("logos.json"):
        logos_by_id.setdefault(logo.get("channel"), []).append(logo)
    streams_by_id: dict[str, list] = {}
    for stream in load("streams.json"):
        streams_by_id.setdefault(stream.get("channel"), []).append(stream)

    ASSETS.mkdir(parents=True, exist_ok=True)
    logo_dir = RES / "drawable-nodpi"
    logo_dir.mkdir(parents=True, exist_ok=True)

    output_channels = []
    for index, entry in enumerate(playlist["channels"]):
        aliases = entry.get("ids") or [entry["id"]]
        primary = entry["id"]
        name = entry.get("name") or (data_by_id.get(primary) or {}).get("name") or pretty_name(primary)
        print(f"[{index}] {name} ({primary})")

        raw_streams = []
        seen_urls = set()
        for alias in aliases:
            for stream in streams_by_id.get(alias, []):
                url = stream.get("url")
                if url and url not in seen_urls:
                    seen_urls.add(url)
                    raw_streams.append(stream)
        raw_streams.sort(key=stream_score, reverse=True)
        streams = []
        for stream in raw_streams[:MAX_STREAMS]:
            streams.append({
                "url": stream["url"],
                "quality": stream.get("quality"),
                "userAgent": stream.get("user_agent"),
                "referrer": stream.get("referrer"),
            })
        print(f"    streams: {len(streams)} (of {len(raw_streams)}), "
              f"best={raw_streams[0]['quality'] if raw_streams else '-'}")

        logo_name = None
        candidates = sorted(
            (logo for alias in aliases for logo in logos_by_id.get(alias, [])),
            key=logo_score, reverse=True,
        )
        for candidate in candidates[:5]:
            image = fetch_image(candidate.get("url"))
            if image is None:
                continue
            logo_name = f"logo_{index}"
            if logo_asset(image, logo_dir / f"{logo_name}.png"):
                break
            logo_name = None
        print(f"    logo: {logo_name or 'text fallback'}")

        output_channels.append({
            "id": primary,
            "name": name,
            "genre": entry["genre"],
            "yt": entry.get("yt"),
            "logoRes": logo_name,
            "streams": streams,
        })

    catalog = {"genreOrder": playlist.get("genreOrder", []), "channels": output_channels}
    target = ASSETS / "catalog.json"
    target.write_text(json.dumps(catalog, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    make_banner(logo_dir / "banner.png")
    for density, size in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        make_icon(folder / "ic_launcher.png", size)

    print(f"\nWrote {target.relative_to(ROOT)} ({target.stat().st_size:,} bytes) "
          f"with {len(output_channels)} channels.")


if __name__ == "__main__":
    main()
