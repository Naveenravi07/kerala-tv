#!/usr/bin/env python3
"""Build the app's compact catalog from the four source JSON files in data/.

Run from anywhere:  python3 tools/build_catalog.py

With --no-image-refresh, logos already bundled in the APK are reused and no
images/icons are downloaded or regenerated. This is what the scheduled GitHub
Action uses when it only wants fresh streams.

Source (large, kept untouched):
  data/channel_list.json  - the channels the app must show
  data/data.json          - channel metadata (names, websites, ...)
  data/logos.json         - candidate channel logos
  data/streams.json       - candidate IPTV streams

Output:
  app/src/main/assets/catalog.json
  app/src/main/res/drawable-nodpi/logo_<n>.png
  ...and, via generate_icons.py, every branded image (banner, launcher icons,
  splash art) derived from app/src/main/assets/logo.png
"""

from __future__ import annotations

import argparse
import io
import json
import re
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "data"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
RES = ROOT / "app" / "src" / "main" / "res"

UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/124 Safari/537.36"

QUALITY_RANK = {"4k": 5, "2160p": 5, "1080p": 4, "720p": 3, "576p": 2, "540p": 2, "396p": 1, "240p": 0}
BAD_LABELS = ("geo-blocked", "not 24/7", "requires subscription", "requires login")
MAX_STREAMS = 5


def load(name: str):
    with (DATA / name).open(encoding="utf-8") as f:
        return json.load(f)


def bundled_logos() -> dict[str, str | None]:
    """Map channel id -> already-bundled drawable name, used by CI refreshes."""
    path = ASSETS / "catalog.json"
    if not path.exists():
        return {}
    try:
        catalog = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError) as exc:
        print(f"! could not read existing catalog for logos: {exc}")
        return {}
    return {
        channel.get("id"): channel.get("logoRes")
        for channel in catalog.get("channels", [])
        if isinstance(channel, dict) and channel.get("id")
    }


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
    from PIL import Image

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
    from PIL import Image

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


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--no-image-refresh",
        action="store_true",
        help="reuse logos already bundled in the APK instead of downloading images",
    )
    args = parser.parse_args(argv)

    playlist = load("channel_list.json")
    data_by_id = {c["id"]: c for c in load("data.json")}
    logos_by_id: dict[str, list] = {}
    if not args.no_image_refresh:
        for logo in load("logos.json"):
            logos_by_id.setdefault(logo.get("channel"), []).append(logo)
    existing_logos = bundled_logos() if args.no_image_refresh else {}
    streams_by_id: dict[str, list] = {}
    for stream in load("streams.json"):
        streams_by_id.setdefault(stream.get("channel"), []).append(stream)

    ASSETS.mkdir(parents=True, exist_ok=True)
    if not args.no_image_refresh:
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

        if args.no_image_refresh:
            logo_name = existing_logos.get(primary)
            print(f"    logo: {logo_name or 'text fallback'} (bundled)")
        else:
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

    # Banner, launcher icons and splash art all come from the app logo.
    if not args.no_image_refresh:
        import generate_icons

        generate_icons.main()

    print(f"\nWrote {target.relative_to(ROOT)} ({target.stat().st_size:,} bytes) "
          f"with {len(output_channels)} channels.")


if __name__ == "__main__":
    main()
