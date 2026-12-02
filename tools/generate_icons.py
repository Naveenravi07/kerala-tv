#!/usr/bin/env python3
"""Derive every branded image in the app from app/src/main/assets/logo.png.

Run from the repo root:  python3 tools/generate_icons.py

Produces:
  res/mipmap-*/ic_launcher.png            legacy launcher icons (48..192 px)
  res/drawable-nodpi/ic_launcher_foreground.png  adaptive-icon foreground
  res/drawable-nodpi/logo.png             in-app splash logo (768 px)
  res/drawable-nodpi/splash_logo.png      Android 12+ system splash icon
                                          (padded so the circular mask keeps
                                          the whole rounded square visible)
  res/drawable-nodpi/banner.png           Android TV launcher banner
"""

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
LOGO = ROOT / "app/src/main/assets/logo.png"
RES = ROOT / "app/src/main/res"

BANNER_BG = (11, 15, 20)  # matches @color/screen_background


def scale_to(im: Image.Image, size: int) -> Image.Image:
    return im.resize((size, size), Image.LANCZOS)


def centered(canvas: Image.Image, im: Image.Image) -> Image.Image:
    x = (canvas.width - im.width) // 2
    y = (canvas.height - im.height) // 2
    canvas.alpha_composite(im, (x, y))
    return canvas


def main() -> None:
    logo = Image.open(LOGO).convert("RGBA")

    # 1. Legacy launcher icons (API 24-25 and any launcher ignoring adaptive icons).
    for dpi, size in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96),
                      ("xxhdpi", 144), ("xxxhdpi", 192)):
        out = RES / f"mipmap-{dpi}/ic_launcher.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        scale_to(logo, size).save(out)

    # 2. Adaptive icon foreground: 108dp canvas, logo scaled into the 72dp
    #    safe zone so circle/rounded-square masks never clip the artwork.
    fg = centered(Image.new("RGBA", (432, 432), (0, 0, 0, 0)),
                  scale_to(logo, 288))
    fg.save(RES / "drawable-nodpi/ic_launcher_foreground.png")

    # 3. In-app splash logo (shown at ~240dp, so 768px stays sharp on xxxhdpi).
    scale_to(logo, 768).save(RES / "drawable-nodpi/logo.png")

    # 4. Android 12+ system splash icon: drawn inside a 240dp circle, so the
    #    logo occupies 70% of the canvas and its corners stay unclipped.
    splash = centered(Image.new("RGBA", (1000, 1000), (0, 0, 0, 0)),
                      scale_to(logo, 700))
    splash.save(RES / "drawable-nodpi/splash_logo.png")

    # 5. Android TV banner (320x180): logo centred on the app background.
    banner = Image.new("RGBA", (320, 180), BANNER_BG + (255,))
    centered(banner, scale_to(logo, 150)).convert("RGB").save(
        RES / "drawable-nodpi/banner.png")

    print("generated icons from", LOGO.relative_to(ROOT))


if __name__ == "__main__":
    main()
