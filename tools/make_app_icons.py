#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""WordSpace APK launcher icon + PXRC-Package-R1001 spatial 3D icon pipeline.

Rebrands the package icons to the same 白瓷液态玻璃 v1 language as
tools/make_store_assets.py / store/icon-1024.jpg and WordSpaceTokens.kt:
warm cream paper, warm ink and the single clay accent with the cream「词」seal.

Outputs (all 1024x1024 PNG, overwriting the bf4b580 cold-blue template art):

  app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png
      Flat Android/PICO launcher icon = flattened composite of the three 3D layers.
  app/src/main/res/drawable/icon_3d_layer_0.png
      R1001 opaque background layer (full-canvas warm gradient; every pixel
      alpha == 255, so the inscribed-circle region is 100% opaque per R1001).
  app/src/main/res/drawable/icon_3d_layer_1.png
      Mid foreground layer: clay orbit rings + warm white glass card.
  app/src/main/res/drawable/icon_3d_layer_2.png
      Top foreground layer: clay gradient seal tile with the cream「词」glyph.
  app/src/main/res/drawable/icon_3d_sdf_0.png .. icon_3d_sdf_2.png
      Grayscale depth/SDF masks in the same role order as the template set
      (sdf_2 = inscribed circle, sdf_1 = card+ring, sdf_0 = top seal).

The resource array order in app/src/main/res/values/drawables_3d.xml is unchanged
([layer_2, layer_1, layer_0] / [sdf_2, sdf_1, sdf_0]). The official PICO toolchain
can regenerate production SDFs later; these masks preserve the template's hand-made
soft-mask convention and keep the package structurally compliant.

Requirements: Pillow + the vendored Noto Sans SC variable font. Run:

    uv run --no-project --with pillow python3 tools/make_app_icons.py
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover
    sys.stderr.write(
        "ERROR: Pillow is required. Run: uv run --no-project --with pillow "
        "python3 tools/make_app_icons.py\n"
    )
    raise SystemExit(2)

ROOT = Path(__file__).resolve().parent.parent
FONT_PATH = ROOT / "tools" / "fonts" / "NotoSansSC-VF.ttf"

S = 1024

# ---- WordSpaceTokens.kt brand palette (RGB) ---------------------------------
PAPER_TOP = (255, 253, 248)     # #FFFDF8 Paper2
PAPER_BOTTOM = (238, 230, 214)  # warm cream gradient end (store pipeline same family)
INK_ON_DARK = (251, 247, 239)   # #FBF7EF InkOnDark (glyph on clay seal)
CLAY = (192, 95, 60)            # #C05F3C Clay
CLAY_TOP = (201, 106, 69)       # seal gradient top (matches store icon tile)
CLAY_BOTTOM = (168, 78, 46)     # #A84E2E ClayStrong
WARM_HAIRLINE = (94, 82, 64)    # rgba(94,82,64) warm hairline

MIPMAP_OUT = ROOT / "app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png"
DRAWABLE_DIR = ROOT / "app/src/main/res/drawable"

# Shared geometry (1024 canvas), centered on (512, 512).
RING_OUTER_R = 440
RING_INNER_R = 392
CARD_BOX = (176, 268, 848, 756)   # 672 x 488 warm white glass card
CARD_RADIUS = 110
SEAL_BOX = (384, 384, 640, 640)   # 256 x 256 clay「词」tile
SEAL_RADIUS = 60


def font(size: int, weight: int = 700) -> ImageFont.FreeTypeFont:
    candidates = [
        FONT_PATH,
        Path("/System/Library/Fonts/PingFang.ttc"),
        Path("/System/Library/Fonts/Hiragino Sans GB.ttc"),
    ]
    for path in candidates:
        try:
            f = ImageFont.truetype(str(path), max(10, int(size)))
            try:
                f.set_variation_by_axes([weight])
            except Exception:
                try:
                    f.set_variation_by_name("Bold" if weight >= 600 else "Regular")
                except Exception:
                    pass
            return f
        except Exception:
            continue
    return ImageFont.load_default()


def gradient_image(size: tuple[int, int], top: tuple[int, int, int],
                    bottom: tuple[int, int, int]) -> Image.Image:
    w, h = size
    column = Image.new("RGB", (1, h))
    px = column.load()
    for y in range(h):
        t = y / max(1, h - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))  # type: ignore
    return column.resize((w, h), Image.Resampling.BILINEAR)


def rounded_mask(size: tuple[int, int], radius: int) -> Image.Image:
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1),
                                        radius=radius, fill=255)
    return m


def draw_center(d: ImageDraw.ImageDraw, cx: float, cy: float, text: str,
                f: ImageFont.ImageFont, fill) -> None:
    box = d.textbbox((0, 0), text, font=f)
    w, h = box[2] - box[0], box[3] - box[1]
    d.text((cx - w / 2 - box[0], cy - h / 2 - box[1]), text, font=f, fill=fill)


def render_background_layer() -> Image.Image:
    """layer_0: opaque warm brand background (R1001 background layer)."""
    img = gradient_image((S, S), PAPER_TOP, PAPER_BOTTOM).convert("RGBA")
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((-260, -300, 560, 520), fill=CLAY + (26,))
    gd.ellipse((520, 560, 1300, 1300), fill=(214, 178, 120, 30))
    glow = glow.filter(ImageFilter.GaussianBlur(120))
    img.alpha_composite(glow)
    return img


def paint_glass_card(layer: Image.Image, box: tuple[int, int, int, int],
                     radius: int) -> None:
    """Paint the warm white glass card onto a transparent layer (no baked shadow)."""
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    grad = gradient_image((w, h), (255, 255, 255), (250, 246, 238)).convert("RGBA")
    alpha_col = Image.new("L", (1, h))
    ap = alpha_col.load()
    for y in range(h):
        t = y / max(1, h - 1)
        ap[0, y] = int(248 + (236 - 248) * t)
    grad.putalpha(alpha_col.resize((w, h), Image.Resampling.BILINEAR))
    layer.paste(grad, (x0, y0), rounded_mask((w, h), radius))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle(box, radius=radius, outline=(255, 255, 255, 235), width=5)
    d.rounded_rectangle((x0 + 5, y0 + 5, x1 - 5, y1 - 5),
                         radius=max(4, radius - 5),
                         outline=WARM_HAIRLINE + (46,), width=2)


def render_mid_layer() -> Image.Image:
    """layer_1: clay orbit rings + warm white glass card (transparent foreground)."""
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    c = S // 2
    for r, alpha, width in ((RING_OUTER_R, 80, 8), (RING_INNER_R, 130, 6)):
        d.ellipse((c - r, c - r, c + r, c + r), outline=CLAY + (alpha,), width=width)
    paint_glass_card(img, CARD_BOX, CARD_RADIUS)
    return img


def render_top_layer() -> Image.Image:
    """layer_2: clay gradient seal tile with the cream「词」glyph."""
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    x0, y0, x1, y1 = SEAL_BOX
    size = (x1 - x0, y1 - y0)
    tile = gradient_image(size, CLAY_TOP, CLAY_BOTTOM).convert("RGBA")
    img.paste(tile, (x0, y0), rounded_mask(size, SEAL_RADIUS))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle(SEAL_BOX, radius=SEAL_RADIUS,
                        outline=(255, 255, 255, 140), width=3)
    draw_center(d, S / 2, S / 2 + 10, "词", font(168, 700), INK_ON_DARK + (255,))
    return img


def render_sdf_circle() -> Image.Image:
    """sdf_2: soft inscribed-circle depth mask for the background plane."""
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    c = S // 2
    d.ellipse((c - 400, c - 400, c + 400, c + 400), fill=255)
    m = m.filter(ImageFilter.GaussianBlur(46))
    return m.convert("RGB")


def render_sdf_card() -> Image.Image:
    """sdf_1: rounded card core + orbit-ring halo depth mask."""
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    x0, y0, x1, y1 = CARD_BOX
    d.rounded_rectangle((x0 + 10, y0 + 10, x1 - 10, y1 - 10),
                        radius=CARD_RADIUS - 8, fill=255)
    c = S // 2
    d.ellipse((c - RING_INNER_R, c - RING_INNER_R, c + RING_INNER_R, c + RING_INNER_R),
              outline=170, width=34)
    m = m.filter(ImageFilter.GaussianBlur(16))
    return m.convert("RGB")


def render_sdf_seal() -> Image.Image:
    """sdf_0: soft rounded-seal depth mask for the top brand mark."""
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle(SEAL_BOX, radius=SEAL_RADIUS, fill=255)
    m = m.filter(ImageFilter.GaussianBlur(26))
    return m.convert("RGB")


def save_png(image: Image.Image, path: Path) -> int:
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, format="PNG", optimize=True)
    return path.stat().st_size


def verify_png(path: Path, expect_opaque: bool = False) -> None:
    with Image.open(path) as check:
        assert check.size == (S, S), f"{path.name} size {check.size} != 1024"
        assert check.format == "PNG"
        if expect_opaque:
            alpha = check.convert("RGBA").getchannel("A")
            assert alpha.getextrema()[0] == 255, f"{path.name} has transparent pixels"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate WordSpace app + R1001 icon PNGs.")
    parser.add_argument("--root", type=Path, default=ROOT)
    args = parser.parse_args(argv)
    root = args.root.resolve()
    mipmap = root / "app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png"
    drawable = root / "app/src/main/res/drawable"

    if not FONT_PATH.is_file():
        print(f"ERROR: bundled font missing: {FONT_PATH}", file=sys.stderr)
        return 2

    background = render_background_layer()
    mid = render_mid_layer()
    top = render_top_layer()

    # Flat launcher icon = flattened 3D stack (background -> card/ring -> seal).
    launcher = background.copy()
    launcher.alpha_composite(mid)
    launcher.alpha_composite(top)

    jobs = [
        (mipmap, launcher, True),
        (drawable / "icon_3d_layer_0.png", background, True),
        (drawable / "icon_3d_layer_1.png", mid, False),
        (drawable / "icon_3d_layer_2.png", top, False),
        (drawable / "icon_3d_sdf_2.png", render_sdf_circle(), False),
        (drawable / "icon_3d_sdf_1.png", render_sdf_card(), False),
        (drawable / "icon_3d_sdf_0.png", render_sdf_seal(), False),
    ]

    ok = True
    for path, image, opaque in jobs:
        nbytes = save_png(image, path)
        try:
            verify_png(path, expect_opaque=opaque)
            status = "ok"
        except AssertionError as exc:
            status = f"FAIL: {exc}"
            ok = False
        print(f"[{status}] {path.relative_to(root)} 1024x1024 PNG {nbytes // 1024} KiB")
    print("App icon pipeline complete." if ok else "ERROR: icon verification failed.")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
