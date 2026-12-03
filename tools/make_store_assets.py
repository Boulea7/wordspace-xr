#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""WordSpace store-material pipeline (PICO Vibe Lab / Space Program).

Composes the exact-spec marketing bitmaps for 空间单词卡 / WordSpace from the
REAL Compose screens rendered on the JVM by the Roborazzi/Robolectric
screenshot tests (``app/src/test/kotlin/io/github/boulea7/wordspace/screenshot/
StoreScreenScreenshotTest.kt``). No headset and no adb are involved:

  store/screens/real-today-zh.png            Today home, Chinese (poster hero)
  store/screens/real-today-en.png            Today home, English locale
  store/screens/real-decks-zh.png            Decks page, all three bundled decks
  store/screens/real-decks-top-zh.png        Decks page, import-list CTA at top
  store/screens/real-study-card-front-zh.png Study card front (word + TTS)
  store/screens/real-study-card-back-zh.png  Study card back + four grade buttons
  store/screens/real-stats-board-zh.png      520x720dp live stats board (portrait)

Regenerate the screenshots first:

  JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \\
  ANDROID_HOME=$HOME/Library/Android/sdk \\
  ./gradlew --offline :app:recordStoreScreens

Then build the store JPGs (Pillow required; the repo uses an ephemeral uv env):

  uv run --no-project --with pillow python3 tools/make_store_assets.py

or any Python with Pillow installed (the lamp-letters pilot venv also works):

  /tmp/lamp-assets-venv/bin/python tools/make_store_assets.py

Outputs (all exact pixel sizes, JPEG within the submission byte limits):

  store/icon-1024.jpg            1024x1024 JPG <= 4 MiB  (brand lockup icon)
  store/poster-2560x1440.jpg     2560x1440 JPG <= 5 MiB  (title left / real Today right)
  store/square-poster-1024.jpg  1024x1024 JPG <= 5 MiB  (Space Program square)
  store/detail-1.jpg .. 6.jpg    2560x1440 JPG <= 5 MiB  (real-screen feature frames)

The poster keeps the original left-title / right-interface layout and its exact
copy; the six detail frames keep their original numbered headlines and feature
copy, while the old hand-drawn mock UI is replaced by the real JVM renders.
Copy that described the removed mock graphics (fabricated preview-table numbers,
drawn charts) was deleted or rewritten to describe what the real frames show.

The visual language follows app/src/main/kotlin/.../tokens/WordSpaceTokens.kt
(白瓷液态玻璃 v1): warm cream paper (#FFFDF8/#FAF8F3/#F4F1EA), warm ink
(#23201A/#4C463C/#6B6354), the single clay accent (#C05F3C/#A84E2E) and the
four grade semantic tiles. Glass frames use white reflective rims and warm
translucent hairlines only -- never black/dark-gray solid strokes. All Chinese
text is rendered with the vendored SIL-OFL Noto Sans SC variable font
(tools/fonts/, license alongside). No emoji are used; feature icons are vector
primitives. The composition pattern mirrors the read-only pilot reference
../lamp-letters-xr/tools/make_poster.py.
"""

from __future__ import annotations

import argparse
import io
import math
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover
    sys.stderr.write(
        "ERROR: Pillow is required. Run: uv run --no-project --with pillow "
        "python3 tools/make_store_assets.py\n"
    )
    raise SystemExit(2)

ROOT = Path(__file__).resolve().parent.parent
FONT_PATH = ROOT / "tools" / "fonts" / "NotoSansSC-VF.ttf"
SCREENS_DIR = ROOT / "store" / "screens"

W, H = 2560, 1440
SQUARE = 1024
ICON_MAX = 4 * 1024 * 1024
POSTER_MAX = 5 * 1024 * 1024

# ---- WordSpaceTokens.kt brand palette (RGB) ---------------------------------
PAPER_TOP = (255, 253, 248)     # #FFFDF8 Paper2
PAPER_BOTTOM = (239, 232, 218)  # warm cream gradient end
PAPER_DEEP = (244, 241, 234)    # #F4F1EA Paper0
INK = (35, 32, 26)              # #23201A Ink1
INK2 = (76, 70, 60)             # #4C463C Ink2
INK3 = (107, 99, 84)            # #6B6354 Ink3
INK_ON_DARK = (251, 247, 239)   # #FBF7EF
CLAY = (192, 95, 60)            # #C05F3C
CLAY_STRONG = (168, 78, 46)     # #A84E2E
CLAY_SOFT_BG = (246, 231, 220)  # TileClayBg
GREEN = (63, 122, 91)
GREEN_STRONG = (51, 99, 73)
GREEN_SOFT_BG = (231, 237, 225)
AMBER = (176, 125, 43)
AMBER_STRONG = (122, 78, 13)
AMBER_SOFT_BG = (247, 236, 216)
ROSE = (178, 64, 47)
ROSE_STRONG = (150, 57, 47)
ROSE_SOFT_BG = (247, 229, 224)
TRACK = (230, 225, 216)
WARM_SHADOW = (66, 54, 38)
WHITE = (255, 255, 255)

# Canonical real-screen files produced by :app:recordStoreScreens.
SCREEN_FILES = {
    "today_zh": "real-today-zh.png",
    "today_en": "real-today-en.png",
    "decks_all": "real-decks-zh.png",
    "decks_top": "real-decks-top-zh.png",
    "card_front": "real-study-card-front-zh.png",
    "card_back": "real-study-card-back-zh.png",
    "stats_board": "real-stats-board-zh.png",
}


# --------------------------------------------------------------------------- #
# Fonts and text
# --------------------------------------------------------------------------- #

def font(size: int, weight: int = 700) -> ImageFont.FreeTypeFont:
    candidates = [
        FONT_PATH,
        Path("/System/Library/Fonts/PingFang.ttc"),
        Path("/System/Library/Fonts/Hiragino Sans GB.ttc"),
        Path("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"),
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


def text_size(draw: ImageDraw.ImageDraw, text: str, f: ImageFont.ImageFont) -> tuple[float, float]:
    box = draw.textbbox((0, 0), text, font=f)
    return box[2] - box[0], box[3] - box[1]


def draw_center(
    draw: ImageDraw.ImageDraw, cx: float, cy: float, text: str,
    f: ImageFont.ImageFont, fill: tuple[int, int, int, int] | tuple[int, int, int],
) -> None:
    """Draw text centered on the ink bounding box around (cx, cy)."""
    box = draw.textbbox((0, 0), text, font=f)
    w, h = box[2] - box[0], box[3] - box[1]
    draw.text((cx - w / 2 - box[0], cy - h / 2 - box[1]), text, font=f, fill=fill)


def draw_left_top(
    draw: ImageDraw.ImageDraw, x: float, y: float, text: str,
    f: ImageFont.ImageFont, fill: tuple[int, int, int, int] | tuple[int, int, int],
) -> None:
    draw.text((x, y), text, font=f, fill=fill)


def _tokenize(text: str) -> list[tuple[str, str]]:
    tokens: list[tuple[str, str]] = []
    i = 0
    while i < len(text):
        ch = text[i]
        if ch == "\n":
            tokens.append(("nl", ch)); i += 1
        elif ch.isspace():
            j = i
            while j < len(text) and text[j].isspace():
                j += 1
            tokens.append(("space", text[i:j])); i = j
        elif ord(ch) > 0x2E7F:
            tokens.append(("cjk", ch)); i += 1
        else:
            j = i
            while j < len(text) and not text[j].isspace() and ord(text[j]) <= 0x2E7F:
                j += 1
            tokens.append(("word", text[i:j])); i = j
    return tokens


def wrap_cjk(draw: ImageDraw.ImageDraw, text: str, f: ImageFont.ImageFont, max_width: int) -> list[str]:
    lines: list[str] = []
    current = ""
    for kind, token in _tokenize(text):
        if kind == "nl":
            lines.append(current.rstrip()); current = ""; continue
        if kind == "space":
            if current and not current.endswith(" "):
                current += " "
            continue
        candidate = current + token
        if text_size(draw, candidate, f)[0] <= max_width or not current.strip():
            current = candidate
        else:
            lines.append(current.rstrip())
            current = token
    if current.strip():
        lines.append(current.rstrip())
    return lines


def draw_block(
    draw: ImageDraw.ImageDraw, text: str, xy: tuple[int, int], f: ImageFont.ImageFont,
    fill: tuple[int, int, int, int] | tuple[int, int, int], max_width: int,
    line_gap: int = 12,
) -> int:
    x, y = xy
    for line in wrap_cjk(draw, text, f, max_width):
        draw.text((x, y), line, font=f, fill=fill)
        y += f.size + line_gap
    return y - line_gap


# --------------------------------------------------------------------------- #
# Backgrounds, glass surfaces and vector icons
# --------------------------------------------------------------------------- #

def gradient_image(size: tuple[int, int], top: tuple[int, int, int], bottom: tuple[int, int, int]) -> Image.Image:
    w, h = size
    column = Image.new("RGB", (1, h))
    px = column.load()
    for y in range(h):
        t = y / max(1, h - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))  # type: ignore
    return column.resize((w, h), Image.Resampling.BILINEAR)


def add_glows(canvas: Image.Image, strength: float = 1.0) -> None:
    w, h = canvas.size
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    blobs = [
        ((-w * 0.16, -h * 0.30, w * 0.46, h * 0.52), CLAY, int(34 * strength)),
        ((w * 0.60, h * 0.52, w * 1.18, h * 1.22), (214, 178, 120), int(34 * strength)),
        ((w * 0.34, -h * 0.22, w * 0.92, h * 0.34), (120, 160, 140), int(22 * strength)),
    ]
    for box, color, alpha in blobs:
        d.ellipse(box, fill=color + (max(0, min(255, alpha)),))
    layer = layer.filter(ImageFilter.GaussianBlur(int(110 * min(w, h) / 1440 + 30)))
    canvas.alpha_composite(layer)


def new_canvas(w: int, h: int) -> Image.Image:
    canvas = gradient_image((w, h), PAPER_TOP, PAPER_BOTTOM).convert("RGBA")
    add_glows(canvas)
    return canvas


def rounded_mask(size: tuple[int, int], radius: int) -> Image.Image:
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius=radius, fill=255)
    return m


def glass_card(
    canvas: Image.Image, box: tuple[int, int, int, int], radius: int,
    top: tuple[int, int, int, int] = (255, 255, 255, 252),
    bottom: tuple[int, int, int, int] = (250, 247, 240, 244),
    shadow: bool = True, rim: bool = True, rim_width: int = 4,
) -> ImageDraw.ImageDraw:
    """Paint a warm white glass panel; return the draw context."""
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    if shadow:
        sh = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh)
        sd.rounded_rectangle((x0, y0 + 24, x1, y1 + 24), radius=radius, fill=WARM_SHADOW + (78,))
        sh = sh.filter(ImageFilter.GaussianBlur(30))
        canvas.alpha_composite(sh)
    grad = gradient_image((w, h), top[:3], bottom[:3]).convert("RGBA")
    # Apply alpha stops: build an alpha gradient approximating the two fills.
    alpha_col = Image.new("L", (1, h))
    ap = alpha_col.load()
    for y in range(h):
        t = y / max(1, h - 1)
        ap[0, y] = int(top[3] + (bottom[3] - top[3]) * t)
    alpha_col = alpha_col.resize((w, h), Image.Resampling.BILINEAR)
    grad.putalpha(alpha_col)
    mask = rounded_mask((w, h), radius)
    canvas.paste(grad, (x0, y0), mask)
    d = ImageDraw.Draw(canvas)
    if rim:
        d.rounded_rectangle(box, radius=radius, outline=(255, 255, 255, 235), width=rim_width)
        d.rounded_rectangle(
            (x0 + rim_width, y0 + rim_width, x1 - rim_width, y1 - rim_width),
            radius=max(4, radius - rim_width), outline=(94, 82, 64, 46), width=2,
        )
    return d


def pill(
    d: ImageDraw.ImageDraw, box: tuple[int, int, int, int], fill=None,
    outline=None, width: int = 2, radius: int | None = None,
) -> None:
    r = radius if radius is not None else (box[3] - box[1]) // 2
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


def pill_text(
    canvas: Image.Image, cx: int, cy: int, text: str, f: ImageFont.ImageFont,
    pad_x: int = 30, h: int = 64, bg=None, outline=None, width: int = 2,
    text_fill=INK, radius: int | None = None,
) -> tuple[int, int, int, int]:
    d = ImageDraw.Draw(canvas)
    tw, th = text_size(d, text, f)
    w = int(tw + pad_x * 2)
    box = (int(cx - w / 2), int(cy - h / 2), int(cx + w / 2), int(cy + h / 2))
    pill(d, box, fill=bg, outline=outline, width=width, radius=radius or h // 2)
    draw_center(d, cx, cy + 1, text, f, text_fill)
    return box


def draw_speaker(d: ImageDraw.ImageDraw, cx: float, cy: float, r: float, color, width: int = 7) -> None:
    """Vector speaker glyph (no emoji)."""
    w = r * 0.42
    h = r * 0.62
    d.polygon([
        (cx - r * 0.62, cy - h * 0.32), (cx - r * 0.18, cy - h * 0.32),
        (cx + r * 0.22, cy - h * 0.72), (cx + r * 0.22, cy + h * 0.72),
        (cx - r * 0.18, cy + h * 0.32), (cx - r * 0.62, cy + h * 0.32),
    ], fill=color)
    for i, rr in enumerate((r * 0.52, r * 0.82)):
        d.arc((cx - rr * 0.1, cy - rr, cx + rr * 1.15, cy + rr),
              start=-52, end=52, fill=color, width=width)


def draw_check(d: ImageDraw.ImageDraw, cx: float, cy: float, r: float, color, width: int = 12) -> None:
    d.line([(cx - r * 0.55, cy + r * 0.02), (cx - r * 0.12, cy + r * 0.45),
            (cx + r * 0.6, cy - r * 0.42)], fill=color, width=width, joint="curve")


def draw_shield(d: ImageDraw.ImageDraw, cx: float, cy: float, r: float, color, width: int = 8) -> None:
    pts = [
        (cx, cy - r), (cx + r * 0.82, cy - r * 0.62), (cx + r * 0.72, cy + r * 0.18),
        (cx + r * 0.42, cy + r * 0.72), (cx, cy + r), (cx - r * 0.42, cy + r * 0.72),
        (cx - r * 0.72, cy + r * 0.18), (cx - r * 0.82, cy - r * 0.62),
    ]
    d.line(pts + [pts[0]], fill=color, width=width, joint="curve")
    draw_check(d, cx, cy + r * 0.02, r * 0.42, color, width=max(6, width - 2))


def draw_arrow(d: ImageDraw.ImageDraw, p0: tuple[float, float], p1: tuple[float, float],
               color, width: int = 8, head: int = 26) -> None:
    d.line([p0, p1], fill=color, width=width)
    ang = math.atan2(p1[1] - p0[1], p1[0] - p0[0])
    for da in (math.radians(150), math.radians(-150)):
        d.line([p1, (p1[0] + head * math.cos(ang + da), p1[1] + head * math.sin(ang + da))],
               fill=color, width=width)


def draw_dashed_h(d: ImageDraw.ImageDraw, x0: float, x1: float, y: float, color,
                  width: int = 6, dash: int = 26, gap: int = 18) -> None:
    x = x0
    while x < x1:
        d.line([(x, y), (min(x + dash, x1), y)], fill=color, width=width)
        x += dash + gap


def icon_tile(canvas: Image.Image, box: tuple[int, int, int, int], radius: int,
              bg, glyph: str, glyph_color=CLAY_STRONG) -> None:
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle(box, radius=radius, fill=bg)
    cx = (box[0] + box[2]) / 2
    cy = (box[1] + box[3]) / 2
    w = box[2] - box[0]
    h = box[3] - box[1]
    if glyph == "speaker":
        draw_speaker(d, cx, cy, min(w, h) * 0.30, glyph_color, width=9)
    elif glyph == "shield":
        draw_shield(d, cx, cy, min(w, h) * 0.30, glyph_color, width=9)
    elif glyph == "lock":
        d.rounded_rectangle((cx - w * 0.26, cy - w * 0.02, cx + w * 0.26, cy + w * 0.30),
                            radius=14, fill=glyph_color)
        d.arc((cx - w * 0.20, cy - w * 0.34, cx + w * 0.20, cy + w * 0.06),
              start=180, end=360, fill=glyph_color, width=10)
        d.ellipse((cx - 9, cy + w * 0.08, cx + 9, cy + w * 0.26), fill=WHITE)
    elif glyph == "eye":
        d.ellipse((cx - w * 0.34, cy - w * 0.20, cx + w * 0.34, cy + w * 0.20),
                  outline=glyph_color, width=9)
        d.ellipse((cx - w * 0.10, cy - w * 0.10, cx + w * 0.10, cy + w * 0.10), fill=glyph_color)
    elif glyph == "books":
        for i, (hh, col) in enumerate(((0.62, CLAY), (0.78, CLAY_STRONG), (0.55, GREEN_STRONG))):
            bx = cx - w * 0.30 + i * w * 0.22
            d.rounded_rectangle((bx, cy + w * 0.28 - w * hh, bx + w * 0.15, cy + w * 0.28),
                                radius=8, fill=col)
        d.rounded_rectangle((cx - w * 0.36, cy + w * 0.30, cx + w * 0.36, cy + w * 0.40),
                            radius=8, fill=INK2)
    elif glyph == "cardflip":
        d.rounded_rectangle((cx - w * 0.30, cy - h * 0.34, cx + w * 0.30, cy + h * 0.34),
                            radius=18, outline=glyph_color, width=9)
        d.line([(cx - w * 0.16, cy - h * 0.10), (cx + w * 0.16, cy - h * 0.10)], fill=glyph_color, width=8)
        d.line([(cx - w * 0.16, cy + h * 0.10), (cx + w * 0.06, cy + h * 0.10)], fill=glyph_color, width=8)
    elif glyph == "grades":
        # 四档柱色与应用评级分布条/图例同源（StatsScreen.gradeColor）：
        # 重来 ROSE_STRONG / 困难 AMBER_STRONG / 良好 INK / 简单 GREEN_STRONG。
        cols = (ROSE_STRONG, AMBER_STRONG, INK, GREEN_STRONG)
        for i, col in enumerate(cols):
            bx = cx - w * 0.34 + i * w * 0.19
            d.rounded_rectangle((bx, cy - h * 0.22, bx + w * 0.13, cy + h * 0.22),
                                radius=10, fill=col)
    elif glyph == "cloudoff":
        d.arc((cx - w * 0.34, cy - h * 0.20, cx + w * 0.10, cy + h * 0.26), 180, 360,
              fill=glyph_color, width=9)
        d.rounded_rectangle((cx - w * 0.34, cy - h * 0.02, cx + w * 0.34, cy + h * 0.28),
                            radius=26, outline=glyph_color, width=9)
        d.line([(cx - w * 0.34, cy - h * 0.34), (cx + w * 0.34, cy + h * 0.34)],
               fill=ROSE_STRONG, width=10)
    else:
        draw_center(d, cx, cy, glyph, font(int(min(w, h) * 0.4), 700), glyph_color)


# --------------------------------------------------------------------------- #
# Real-screen framing and bullet cards
# --------------------------------------------------------------------------- #

def cover_fit(image: Image.Image, box_w: int, box_h: int) -> Image.Image:
    """Scale image to cover box, center-crop to exact box size."""
    src_w, src_h = image.size
    scale = max(box_w / src_w, box_h / src_h)
    new_w, new_h = max(1, round(src_w * scale)), max(1, round(src_h * scale))
    resized = image.resize((new_w, new_h), Image.Resampling.LANCZOS)
    left = (new_w - box_w) // 2
    top = (new_h - box_h) // 2
    return resized.crop((left, top, left + box_w, top + box_h))


def contain_box(area: tuple[int, int, int, int], src_size: tuple[int, int]) -> tuple[int, int, int, int]:
    """Largest box with the source aspect ratio that fits inside ``area``."""
    ax0, ay0, ax1, ay1 = area
    aw, ah = ax1 - ax0, ay1 - ay0
    ar = src_size[0] / src_size[1]
    fw, fh = aw, int(aw / ar)
    if fh > ah:
        fh, fw = ah, int(ah * ar)
    fx0 = ax0 + (aw - fw) // 2
    fy0 = ay0 + (ah - fh) // 2
    return (fx0, fy0, fx0 + fw, fy0 + fh)


def frame_screen(
    canvas: Image.Image, shot: Image.Image, box: tuple[int, int, int, int],
    radius: int, shadow: bool = True,
) -> None:
    """Paste a real screenshot into ``box`` with a rounded mask, warm shadow and
    the white reflective rim used by the app's own glass surfaces."""
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    if shadow:
        sh = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh)
        sd.rounded_rectangle((x0, y0 + 24, x1, y1 + 24), radius=radius,
                             fill=WARM_SHADOW + (96,))
        sh = sh.filter(ImageFilter.GaussianBlur(32))
        canvas.alpha_composite(sh)
    mask = rounded_mask((w, h), radius)
    fitted = cover_fit(shot.convert("RGBA"), w, h)
    canvas.paste(fitted, (x0, y0), mask)
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle(box, radius=radius, outline=(255, 255, 255, 235), width=4)
    d.rounded_rectangle(
        (x0 + 4, y0 + 4, x1 - 4, y1 - 4), radius=max(4, radius - 4),
        outline=(94, 82, 64, 40), width=2,
    )


def decorative_rings(canvas: Image.Image, cx: float, cy: float,
                     rings: tuple[tuple[int, int, int], ...] = ((560, 26, 6), (470, 34, 4), (380, 22, 3))) -> None:
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    rd = ImageDraw.Draw(layer)
    for r, alpha, width in rings:
        rd.ellipse((cx - r, cy - r, cx + r, cy + r), outline=CLAY + (alpha,), width=width)
    canvas.alpha_composite(layer)


def bullet_card(
    canvas: Image.Image, bullets: list[str], cx: int, cy: int, max_text_w: int,
    size: int = 34, weight: int = 500, gap: int = 34, radius: int = 36,
    marker_color=CLAY, text_fill=INK2,
) -> tuple[int, int, int, int]:
    """A centered warm-white glass card with clay-dot wrapped bullet lines.

    The card height is measured from the wrapped lines so the copy never
    overflows; returns the card box.
    """
    d = ImageDraw.Draw(canvas)
    f = font(size, weight)
    line_h = f.size + 14
    wrapped = [wrap_cjk(d, item, f, max_text_w) for item in bullets]
    block_h = sum(len(lines) * line_h + gap for lines in wrapped) - gap
    pad_x, pad_y = 42, 44
    card_w = max_text_w + 34 + pad_x * 2
    card_h = block_h + pad_y * 2
    x0 = int(cx - card_w / 2)
    y0 = int(cy - card_h / 2)
    box = (x0, y0, x0 + card_w, y0 + card_h)
    glass_card(canvas, box, radius)
    d = ImageDraw.Draw(canvas)
    ty = y0 + pad_y
    for lines in wrapped:
        dot_cy = ty + f.size // 2 + 4
        d.ellipse((x0 + pad_x, dot_cy - 7, x0 + pad_x + 14, dot_cy + 7), fill=marker_color)
        ly = ty
        for line in lines:
            d.text((x0 + pad_x + 34, ly), line, font=f, fill=text_fill)
            ly += line_h
        ty = ly + gap
    return box


def step_badge(canvas: Image.Image, cx: int, cy: int, label: str,
               size: int = 92, num_size: int = 46) -> None:
    """Clay gradient numbered tile."""
    x0, y0 = int(cx - size / 2), int(cy - size / 2)
    bg = gradient_image((size, size), (201, 106, 69), (168, 78, 46)).convert("RGBA")
    canvas.paste(bg, (x0, y0), rounded_mask((size, size), max(18, size // 4)))
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle((x0, y0, x0 + size, y0 + size), radius=max(18, size // 4),
                        outline=(255, 255, 255, 120), width=3)
    draw_center(d, cx, cy + 2, label, font(num_size, 700), WHITE)


# --------------------------------------------------------------------------- #
# Icon and square poster (unchanged brand lockup from the store pipeline)
# --------------------------------------------------------------------------- #

def render_icon() -> Image.Image:
    S = SQUARE
    canvas = new_canvas(S, S)
    c = S / 2
    # Faint brand rings on a separate layer so alpha is properly composited.
    ring_layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    rd = ImageDraw.Draw(ring_layer)
    for r, alpha, width in ((448, 72, 8), (398, 128, 6)):
        rd.ellipse((c - r, c - r, c + r, c + r), outline=CLAY + (alpha,), width=width)
    canvas.alpha_composite(ring_layer)
    d = ImageDraw.Draw(canvas)
    # Main glass word card.
    box = (148, 232, 876, 806)
    glass_card(canvas, box, 118, top=(255, 255, 255, 253), bottom=(250, 246, 238, 246), rim_width=6)
    d = ImageDraw.Draw(canvas)
    # Clay seal tile with 词.
    tile = (412, 318, 612, 518)
    sh = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sh)
    sd.rounded_rectangle((tile[0], tile[1] + 18, tile[2], tile[3] + 18), radius=48, fill=CLAY_STRONG + (90,))
    sh = sh.filter(ImageFilter.GaussianBlur(22))
    canvas.alpha_composite(sh)
    tg = gradient_image((200, 200), (201, 106, 69), (168, 78, 46)).convert("RGBA")
    tm = rounded_mask((200, 200), 48)
    canvas.paste(tg, (tile[0], tile[1]), tm)
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle(tile, radius=48, outline=(255, 255, 255, 120), width=3)
    draw_center(d, 512, 421, "词", font(128, 700), INK_ON_DARK)
    # WordSpace wordmark + accent bar + Chinese name.
    draw_center(d, 512, 618, "WordSpace", font(74, 700), INK)
    pill(d, (452, 668, 572, 684), fill=CLAY, radius=8)
    draw_center(d, 512, 730, "空间单词卡", font(40, 600), INK3)
    return canvas.convert("RGB")


def render_square(icon_img: Image.Image) -> Image.Image:
    canvas = new_canvas(SQUARE, SQUARE)
    d = ImageDraw.Draw(canvas)
    # Icon tile (the generated 1024 icon artwork) in a rounded square.
    tile = 470
    tx0, ty0 = (SQUARE - tile) // 2, 132
    sh = Image.new("RGBA", (SQUARE, SQUARE), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sh)
    sd.rounded_rectangle((tx0, ty0 + 26, tx0 + tile, ty0 + tile + 26), radius=104,
                          fill=WARM_SHADOW + (90,))
    sh = sh.filter(ImageFilter.GaussianBlur(30))
    canvas.alpha_composite(sh)
    icon_r = icon_img.convert("RGBA").resize((tile, tile), Image.Resampling.LANCZOS)
    mask = rounded_mask((tile, tile), 104)
    canvas.paste(icon_r, (tx0, ty0), mask)
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle((tx0, ty0, tx0 + tile, ty0 + tile), radius=104,
                        outline=(255, 255, 255, 230), width=5)
    draw_center(d, 512, 700, "空间单词卡", font(118, 700), INK)
    draw_center(d, 512, 838, "WordSpace", font(62, 700), CLAY)
    draw_center(d, 512, 930, "2100 离线词卡 · SM-2 · 双窗口", font(34, 500), INK3)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# Wide poster: original left copy + real Today screen on the right
# --------------------------------------------------------------------------- #

POSTER_BADGE = "PICO SPACE PROGRAM · 参赛作品"
POSTER_TITLE_ZH = "空间单词卡"
POSTER_TITLE_EN = "WordSpace"
POSTER_SUBTITLE = (
    "面向 PICO Space Pro 的开源空间背词应用：2100 张离线 ECDICT 词卡、"
    "SM-2 间隔重复、系统 TTS 发音与双窗口实时看板。"
)
POSTER_CHIPS = ["2100 张离线词卡", "SM-2 间隔重复", "系统离线 TTS",
                "CSV/Anki 导入", "双窗口看板", "零权限零收集"]
POSTER_LINE_FREE = "开源免费 · 无广告 · 无账号 · 数据不出设备"
POSTER_FOOTER = "github.com/Boulea7/wordspace-xr  ·  Apache-2.0 开源  ·  简体中文 / English"
POSTER_CAPTION = "今日学习 · 连续 7 天 · 继续学习"


def render_wide_poster(today_zh: Image.Image) -> Image.Image:
    canvas = new_canvas(W, H)
    d = ImageDraw.Draw(canvas)
    lx = 150

    # Contest badge (original copy/geometry).
    bf = font(32, 600)
    bw, bh = text_size(d, POSTER_BADGE, bf)
    pill(d, (lx, 118, lx + int(bw + 64), 192), fill=CLAY, radius=37)
    draw_center(d, lx + int(bw + 64) / 2, 156, POSTER_BADGE, bf, WHITE)

    # Titles.
    d.text((lx - 8, 232), POSTER_TITLE_ZH, font=font(172, 700), fill=INK)
    d.text((lx, 452), POSTER_TITLE_EN, font=font(102, 700), fill=CLAY)

    # Subtitle.
    draw_block(d, POSTER_SUBTITLE, (lx, 606), font(40, 400), INK2, max_width=1010, line_gap=16)

    # Feature chips (flow within the left column).
    cf = font(30, 600)
    cx, cy = lx, 906
    ch_h = 68
    for chip in POSTER_CHIPS:
        cw, _ = text_size(d, chip, cf)
        cw += 56
        if cx + cw > 1210:
            cx = lx
            cy += 90
        pill(d, (cx, cy, cx + cw, cy + ch_h), fill=(255, 255, 255, 236),
             outline=(214, 205, 188, 255), width=2, radius=ch_h // 2)
        draw_center(d, cx + cw / 2, cy + ch_h / 2 + 1, chip, cf, INK)
        cx += cw + 22

    d.text((lx, 1218), POSTER_LINE_FREE, font=font(32, 600), fill=INK2)
    d.text((lx, 1306), POSTER_FOOTER, font=font(28, 400), fill=INK3)

    # Right: decorative rings + the real Today screen in an aspect-matched frame.
    frame_box = (1230, 300, 2416, 1020)  # 1186x720 ~= 2240x1360 (1.647)
    decorative_rings(canvas, 1823, 660)
    frame_screen(canvas, today_zh, frame_box, radius=44)

    # Caption pill under the frame (labels the real screen).
    cap_f = font(34, 600)
    cw, _ = text_size(d, POSTER_CAPTION, cap_f)
    cap_w = int(cw + 64)
    cap_box = (frame_box[0], 1056, frame_box[0] + cap_w, 1128)
    pill(d, cap_box, fill=INK + (238,), radius=36)
    draw_center(d, (cap_box[0] + cap_box[2]) / 2, 1093, POSTER_CAPTION, cap_f, INK_ON_DARK)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# Detail header / footer (unchanged)
# --------------------------------------------------------------------------- #

def detail_header(canvas: Image.Image, idx: int, zh: str, en: str) -> None:
    d = ImageDraw.Draw(canvas)
    badge = (110, 88, 206, 184)
    bg = gradient_image((96, 96), (201, 106, 69), (168, 78, 46)).convert("RGBA")
    canvas.paste(bg, (badge[0], badge[1]), rounded_mask((96, 96), 26))
    d = ImageDraw.Draw(canvas)
    draw_center(d, 158, 138, f"{idx:02d}", font(46, 700), WHITE)
    d.text((238, 92), zh, font=font(82, 700), fill=INK)
    d.text((242, 196), en, font=font(38, 600), fill=CLAY_STRONG)
    d.line([(110, 286), (2450, 286)], fill=(94, 82, 64, 42), width=2)


def detail_footer(canvas: Image.Image) -> None:
    d = ImageDraw.Draw(canvas)
    f = font(28, 500)
    d.text((110, 1362), "空间单词卡 WordSpace · 开源空间背词应用", font=f, fill=INK3)
    right = "github.com/Boulea7/wordspace-xr"
    rw, _ = text_size(d, right, f)
    d.text((2450 - rw, 1362), right, font=f, fill=INK3)


# --------------------------------------------------------------------------- #
# Detail 1: the two-sided word card (real card front) + original feature rows
# --------------------------------------------------------------------------- #

def render_detail_1(card_front: Image.Image) -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 1, "一张卡，记住一个单词", "Two-sided spatial word card")

    frame_box = contain_box((90, 330, 1500, 1330), card_front.size)
    frame_screen(canvas, card_front, frame_box, radius=44)

    rows = [
        ("speaker", "系统离线 TTS", "单词自动朗读，语速 0.8 / 1.0 / 1.2× 可调", CLAY_SOFT_BG, CLAY_STRONG),
        ("cardflip", "双面玻璃卡", "绕轴翻面，开启减少动效时改为淡入", GREEN_SOFT_BG, GREEN_STRONG),
        ("grades", "四档评级", "重来 / 困难 / 良好 / 简单，间隔实时预览", AMBER_SOFT_BG, AMBER_STRONG),
    ]
    ry = 360
    for glyph, title, sub, bg, ink in rows:
        box = (1560, ry, 2450, ry + 250)
        glass_card(canvas, box, 36)
        d = ImageDraw.Draw(canvas)
        icon_tile(canvas, (1600, ry + 64, 1724, ry + 188), 30, bg, glyph, ink)
        d.text((1768, ry + 48), title, font=font(46, 700), fill=INK)
        draw_block(d, sub, (1768, ry + 126), font(29, 400), INK3, max_width=640, line_gap=8)
        ry += 292
    pill_text(canvas, 2005, 1290, "首启选词，30 秒内见到第一张卡", font(32, 700),
              pad_x=34, h=76, bg=CLAY, text_fill=WHITE)
    detail_footer(canvas)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# Detail 2: three steps with three real screens (decks / card front / back)
# --------------------------------------------------------------------------- #

def render_detail_2(decks_all: Image.Image, card_front: Image.Image, card_back: Image.Image) -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 2, "三步开始今天的学习", "Onboarding · Study · Grade")
    d = ImageDraw.Draw(canvas)

    cols = [(110, 830), (890, 1610), (1670, 2390)]
    shots = [decks_all, card_front, card_back]
    panels = [
        ("选择词库", "CET-4 核心 1000 · CET-6 核心 800 · 日常高频 300；也可直接导入自己的词表"),
        ("学习翻面", "单词、音标、词性、释义与离线发音；卡片不自动消失，按自己的节奏翻面"),
        ("四档评级", "SM-2 实时计算下次间隔；一张卡两次「重来」自动进入错词本"),
    ]
    frame_y = (372, 809)
    for i, ((x0, x1), shot, (title, body)) in enumerate(zip(cols, shots, panels), 1):
        cx = (x0 + x1) / 2
        # Numbered step chip sits in the band between the header rule and the
        # frame so it never covers the real screen's own header.
        step_badge(canvas, cx, 332, f"0{i}", size=64, num_size=34)
        frame_box = (x0, frame_y[0], x1, frame_y[1])
        frame_screen(canvas, shot, frame_box, radius=36)
        glass_card(canvas, (x0, 832, x1, 1130), 40)
        d = ImageDraw.Draw(canvas)
        draw_center(d, cx, 898, title, font(50, 700), INK)
        draw_block(d, body, (x0 + 44, 958), font(30, 400), INK2,
                   max_width=(x1 - x0 - 88), line_gap=12)

    for ax in (860, 1640):
        draw_arrow(d, (ax - 22, 590), (ax + 22, 590), CLAY, width=9, head=22)
    draw_center(d, W / 2, 1250, "首启引导：欢迎 → 选择词库 → 每日新词量 → 第一张卡",
                font(34, 500), INK3)
    detail_footer(canvas)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# Detail 3: the main Today window + the real stats board, one shared state
# --------------------------------------------------------------------------- #

def render_detail_3(today_zh: Image.Image, stats_board: Image.Image) -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 3, "主窗口 + 实时统计看板", "Two windows, one shared state")
    d = ImageDraw.Draw(canvas)

    # Sync connector behind the frames (the frame pastes cover the line ends).
    draw_dashed_h(d, 1560, 1760, 792, CLAY + (200,), width=6)
    d.ellipse((1584, 784, 1600, 800), fill=CLAY)
    d.ellipse((1720, 784, 1736, 800), fill=CLAY)

    today_box = contain_box((110, 330, 1600, 1300), today_zh.size)
    board_box = contain_box((1680, 330, 2450, 1300), stats_board.size)
    frame_screen(canvas, today_zh, today_box, radius=44)
    frame_screen(canvas, stats_board, board_box, radius=40)

    pill_text(canvas, 1657, 700, "状态实时同步", font(26, 700), pad_x=26, h=60,
              bg=(255, 255, 255, 248), outline=CLAY + (180,), width=2, text_fill=CLAY_STRONG)
    detail_footer(canvas)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# Detail 4: importing your own word lists (real Decks top frame + accurate copy)
# --------------------------------------------------------------------------- #

IMPORT_BULLETS = [
    "支持 CSV、TSV、分号/竖线与 Anki 纯文本",
    "UTF-8 / GBK 编码与分隔符自动识别",
    "预览前 10 行，统计总行数、无效与重复",
    "确认后新建词库，原子写入并立即开始学习",
]


def render_detail_4(decks_top: Image.Image) -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 4, "导入你自己的词表", "CSV / TSV / Anki plain-text import")

    frame_box = contain_box((90, 320, 1580, 1400), decks_top.size)
    frame_screen(canvas, decks_top, frame_box, radius=44)

    frame_cy = (frame_box[1] + frame_box[3]) / 2
    bullet_card(canvas, IMPORT_BULLETS, cx=2020, cy=int(frame_cy), max_text_w=720,
                size=36, gap=36)
    detail_footer(canvas)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# Detail 5: statistics story anchored by the real stats board window
# --------------------------------------------------------------------------- #

STATS_BULLETS = [
    "四个统计磁贴：连续天数、累计学习卡片、累计评级、近 30 天保持率",
    "评级分布堆叠条加四档图例，颜色与学习页评级按钮同源",
    "近 7 天评级柱、未来 7 天到期预测与三个词库的学习进度",
    "独立看板窗口与主窗口共享状态，评级后数字与图表即时同步",
]


def render_detail_5(stats_board: Image.Image) -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 5, "统计页：复习数据一眼看清",
                  "Statistics · retention · 7-day forecast · deck progress")

    frame_box = contain_box((1700, 320, 2470, 1330), stats_board.size)
    frame_screen(canvas, stats_board, frame_box, radius=40)

    frame_cy = (frame_box[1] + frame_box[3]) / 2
    bullet_card(canvas, STATS_BULLETS, cx=855, cy=int(frame_cy), max_text_w=1360,
                size=36, gap=40)
    detail_footer(canvas)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# Detail 6: offline / zero-permission / accessible (real English Today frame
# anchors the bilingual claim; the four original trust tiles stay)
# --------------------------------------------------------------------------- #

TRUST_TILES = [
    ("shield", GREEN_SOFT_BG, GREEN_STRONG, "零权限声明",
     "Manifest 无任何 uses-permission，合并 APK 无 INTERNET"),
    ("cloudoff", CLAY_SOFT_BG, CLAY_STRONG, "完全离线",
     "无网络请求、无统计 SDK、无登录账号，TTS 由系统引擎提供"),
    ("lock", GREEN_SOFT_BG, GREEN_STRONG, "数据只在本机",
     "私有目录原子写入加 .bak 备份，设置内可一键清空全部数据"),
    ("eye", AMBER_SOFT_BG, AMBER_STRONG, "双语与无障碍",
     "中英即时切换、三档字号、减少透明度与动效、60dp 热区"),
]


def render_detail_6(today_en: Image.Image) -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 6, "离线、零权限、为空间而生", "Offline · zero permissions · accessible")

    frame_box = contain_box((90, 320, 1470, 1360), today_en.size)
    frame_screen(canvas, today_en, frame_box, radius=44)

    ry = 330
    for glyph, bg, ink, title, body in TRUST_TILES:
        box = (1530, ry, 2450, ry + 208)
        glass_card(canvas, box, 40)
        d = ImageDraw.Draw(canvas)
        icon_tile(canvas, (1566, ry + 44, 1686, ry + 164), 36, bg, glyph, ink)
        d.text((1728, ry + 38), title, font=font(40, 700), fill=INK)
        draw_block(d, body, (1728, ry + 104), font(27, 400), INK2, max_width=680, line_gap=8)
        ry += 226

    # License / provenance strip (carried over from the original attribution band).
    lic_box = (1530, 1240, 2450, 1330)
    glass_card(canvas, lic_box, 28, shadow=False)
    d = ImageDraw.Draw(canvas)
    draw_center(d, 1990, 1286, "代码 Apache-2.0 · 内置词库 ECDICT (MIT) © skywind3000 / Linwei",
                font(24, 500), INK2)
    detail_footer(canvas)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# Export + verification
# --------------------------------------------------------------------------- #

def save_jpg_limited(image: Image.Image, path: Path, max_bytes: int) -> int:
    path.parent.mkdir(parents=True, exist_ok=True)
    rgb = image.convert("RGB")
    quality = 92
    while quality >= 55:
        buf = io.BytesIO()
        rgb.save(buf, format="JPEG", quality=quality, optimize=True, progressive=False)
        data = buf.getvalue()
        if len(data) <= max_bytes or quality == 55:
            path.write_bytes(data)
            return len(data)
        quality -= 4
    raise RuntimeError(f"could not compress {path.name} under {max_bytes} bytes")


def load_shot(path: Path, role: str) -> Image.Image:
    if not path.exists():
        sys.stderr.write(
            f"ERROR: {role} screenshot not found: {path}\n"
            "       Generate the real Compose screens first:\n"
            "       JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 "
            "ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew --offline :app:recordStoreScreens\n"
        )
        raise SystemExit(2)
    img = Image.open(path)
    print(f"[..] {role:12s} {path.name} ({img.size[0]}x{img.size[1]})")
    return img


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate WordSpace store JPG materials from real Compose screenshots.")
    parser.add_argument("--root", type=Path, default=ROOT)
    parser.add_argument("--out-dir", type=Path, default=None)
    parser.add_argument("--screens-dir", type=Path, default=None,
                        help="Screenshot directory (default: <root>/store/screens)")
    args = parser.parse_args(argv)
    root = args.root.resolve()
    out_dir = (args.out_dir or (root / "store")).resolve()
    screens_dir = (args.screens_dir or (root / "store" / "screens")).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)

    if not FONT_PATH.is_file():
        print(f"ERROR: bundled font missing: {FONT_PATH}", file=sys.stderr)
        return 2

    shots = {
        key: load_shot(screens_dir / filename, key)
        for key, filename in SCREEN_FILES.items()
    }

    icon = render_icon()
    jobs: list[tuple[str, Image.Image, tuple[int, int], int]] = [
        ("icon-1024.jpg", icon, (SQUARE, SQUARE), ICON_MAX),
        ("poster-2560x1440.jpg", render_wide_poster(shots["today_zh"]), (W, H), POSTER_MAX),
        ("square-poster-1024.jpg", render_square(icon), (SQUARE, SQUARE), POSTER_MAX),
        ("detail-1.jpg", render_detail_1(shots["card_front"]), (W, H), POSTER_MAX),
        ("detail-2.jpg", render_detail_2(shots["decks_all"], shots["card_front"], shots["card_back"]), (W, H), POSTER_MAX),
        ("detail-3.jpg", render_detail_3(shots["today_zh"], shots["stats_board"]), (W, H), POSTER_MAX),
        ("detail-4.jpg", render_detail_4(shots["decks_top"]), (W, H), POSTER_MAX),
        ("detail-5.jpg", render_detail_5(shots["stats_board"]), (W, H), POSTER_MAX),
        ("detail-6.jpg", render_detail_6(shots["today_en"]), (W, H), POSTER_MAX),
    ]

    ok = True
    for name, image, (ew, eh), max_b in jobs:
        path = out_dir / name
        nbytes = save_jpg_limited(image, path, max_b)
        with Image.open(path) as check:
            size_ok = check.size == (ew, eh)
            fmt_ok = check.format == "JPEG"
        bytes_ok = nbytes <= max_b
        good = size_ok and fmt_ok and bytes_ok
        ok = ok and good
        print(f"[{'ok' if good else 'FAIL'}] store/{name} {ew}x{eh} JPEG "
              f"{nbytes // 1024} KiB (limit {max_b // (1024 * 1024)} MiB)")
    print("Store asset pipeline complete: poster/detail frames use the real Compose JVM renders."
          if ok else "ERROR: one or more assets failed verification.")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
