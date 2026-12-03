#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""WordSpace store-material pipeline (PICO Vibe Lab / Space Program).

Generates the exact-spec marketing bitmaps for the 空间单词卡 WordSpace listing:

  store/icon-1024.jpg            1024x1024 JPG <= 4 MiB  (form/contest icon)
  store/poster-2560x1440.jpg     2560x1440 JPG <= 5 MiB  (required wide poster)
  store/square-poster-1024.jpg   1024x1024 JPG <= 5 MiB  (Space Program square)
  store/detail-1.jpg .. 6.jpg    2560x1440 JPG <= 5 MiB  (designed feature frames)

The visual language follows app/src/main/kotlin/.../tokens/WordSpaceTokens.kt
(白瓷液态玻璃 v1): warm cream paper (#FFFDF8/#FAF8F3/#F4F1EA), warm ink
(#23201A/#4C463C/#6B6354), single clay accent (#C05F3C/#A84E2E) and the four
grade semantic tiles. All Chinese text is rendered with the vendored SIL-OFL
Noto Sans SC variable font (tools/fonts/, license alongside). No emoji are used;
icons are drawn as vector primitives. The detail frames are designed feature
graphics built from real bundled-deck rows (ECDICT MIT), NOT device screenshots;
real Space Pro captures should replace or supplement them before final judging.

The pipeline structure (CJK wrapping, size-limited JPEG export, exact pixel
verification) is adapted from the read-only reference tools
vibelab-starter/tools/make_icon.py and make_poster.py.

Requirements: Pillow. Run with the ephemeral uv environment (no repo venv):

    uv run --no-project --with pillow python3 tools/make_store_assets.py

or any Python with Pillow installed:  python3 tools/make_store_assets.py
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

# Real rows from app/src/main/assets/decks/*.tsv (example columns are empty in
# the bundled ECDICT-derived decks; phonetics are the deck's own respellings).
WORD_HERO = ("create", "kri:'eit", "vt", "创造；建造；引起")
IMPORT_ROWS = [
    ("create", "kri:'eit", "vt", "创造；建造；引起"),
    ("state", "steit", "n", "州；状态；情形"),
    ("business", "'biznis", "n", "生意；事情；业务"),
    ("issue", "'isju", "n", "发行；问题；后果"),
    ("recipe", "'resipi", "n", "食谱；处方；秘诀"),
]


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
# The WordSpace study card mock (real deck content)
# --------------------------------------------------------------------------- #

# 评级四档磁贴必须与 WordSpaceTokens.kt / StudyScreen GradeButton 的映射 1:1：
# 重来 = ROSE 柔底（TileRoseBg #F7E5E0）+ ROSE_STRONG 深砖红字（DangerInk #96392F）；
# 困难 = AMBER 柔底（WarnSurface #F7ECD8）+ AMBER_STRONG 深琥珀字（WarnInk #7A4E0D）；
# 良好 = INK（Ink1 #23201A）暖近黑实底 + INK_ON_DARK（#FBF7EF）奶白字——四档中
# 唯一深色 prominent 主按钮（SPEC 13.3「良好 / 每屏唯一主 CTA」）；
# 简单 = GREEN_SOFT_BG（OkSurface #E7EDE1）+ GREEN_STRONG 深绿字（OkInk #336349）。
GRADE_TILES = [
    ("重来", ROSE_SOFT_BG, ROSE_STRONG),
    ("困难", AMBER_SOFT_BG, AMBER_STRONG),
    ("良好", INK, INK_ON_DARK),
    ("简单", GREEN_SOFT_BG, GREEN_STRONG),
]


def draw_study_card(canvas: Image.Image, box: tuple[int, int, int, int], s: float = 1.0) -> None:
    d = glass_card(canvas, box, int(52 * s), top=(255, 255, 255, 253),
                   bottom=(252, 249, 243, 247), rim_width=max(3, int(4 * s)))
    x0, y0, x1, y1 = box
    pad = int(58 * s)
    ix0, ix1 = x0 + pad, x1 - pad

    # Deck chip + TTS button.
    chip_f = font(int(29 * s), 600)
    chip_text = "CET-4 核心词"
    cw, ch = text_size(d, chip_text, chip_f)
    chip_h = int(62 * s)
    pill(d, (ix0, y0 + pad, ix0 + int(cw + 56 * s), y0 + pad + chip_h),
         fill=CLAY_SOFT_BG, radius=chip_h // 2)
    draw_left_top(d, ix0 + int(28 * s), y0 + pad + int(13 * s), chip_text, chip_f, CLAY_STRONG)

    sp_cx, sp_cy, sp_r = ix1 - int(46 * s), y0 + pad + chip_h // 2, int(46 * s)
    d.ellipse((sp_cx - sp_r, sp_cy - sp_r, sp_cx + sp_r, sp_cy + sp_r), fill=CLAY_SOFT_BG)
    draw_speaker(d, sp_cx, sp_cy, sp_r * 0.62, CLAY_STRONG, width=max(4, int(6 * s)))

    # Word + phonetic.
    word, phon, pos, meaning = WORD_HERO
    wf = font(int(132 * s), 700)
    draw_left_top(d, ix0 - 4, y0 + pad + int(104 * s), word, wf, INK)
    pf = font(int(46 * s), 500)
    draw_left_top(d, ix0 + 2, y0 + pad + int(268 * s), phon, pf, INK3)

    # POS pill + meaning.
    mf = font(int(54 * s), 600)
    pos_f = font(int(34 * s), 700)
    pos_w, pos_h = text_size(d, pos, pos_f)
    pos_box = (ix0, y0 + pad + int(352 * s), ix0 + int(pos_w + 44 * s), y0 + pad + int(424 * s))
    pill(d, pos_box, fill=CLAY_SOFT_BG, radius=int(20 * s))
    draw_center(d, (pos_box[0] + pos_box[2]) / 2, (pos_box[1] + pos_box[3]) / 2 + 1, pos, pos_f, CLAY_STRONG)
    draw_left_top(d, pos_box[2] + int(28 * s), y0 + pad + int(356 * s), meaning, mf, INK2)

    # Divider + hint.
    dy = y0 + pad + int(486 * s)
    d.line([(ix0, dy), (ix1, dy)], fill=(94, 82, 64, 40), width=max(2, int(2 * s)))
    hf = font(int(30 * s), 500)
    hint = "点击卡片翻面 · 系统离线 TTS 发音"
    draw_left_top(d, ix0, dy + int(26 * s), hint, hf, INK3)

    # Grade buttons.
    gf = font(int(36 * s), 700)
    gh = int(82 * s)
    gy1 = y1 - pad
    gy0 = gy1 - gh
    gap = int(22 * s)
    gw = (ix1 - ix0 - gap * 3) // 4
    for i, (label, bg, ink) in enumerate(GRADE_TILES):
        gx0 = ix0 + i * (gw + gap)
        pill(d, (gx0, gy0, gx0 + gw, gy1), fill=bg, radius=int(22 * s))
        draw_center(d, gx0 + gw / 2, (gy0 + gy1) / 2 + 1, label, gf, ink)


# --------------------------------------------------------------------------- #
# Icon and posters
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


def render_wide_poster() -> Image.Image:
    canvas = new_canvas(W, H)
    d = ImageDraw.Draw(canvas)
    lx = 150

    # Contest badge.
    bf = font(32, 600)
    badge = "PICO SPACE PROGRAM · 参赛作品"
    bw, bh = text_size(d, badge, bf)
    pill(d, (lx, 118, lx + int(bw + 64), 192), fill=CLAY, radius=37)
    draw_center(d, lx + int(bw + 64) / 2, 156, badge, bf, WHITE)

    # Titles.
    d.text((lx - 8, 232), "空间单词卡", font=font(172, 700), fill=INK)
    d.text((lx, 452), "WordSpace", font=font(102, 700), fill=CLAY)

    # Subtitle.
    sub = ("面向 PICO Space Pro 的开源空间背词应用：2100 张离线 ECDICT 词卡、"
           "SM-2 间隔重复、系统 TTS 发音与双窗口实时看板。")
    draw_block(d, sub, (lx, 606), font(40, 400), INK2, max_width=1010, line_gap=16)

    # Feature chips (flow within left column).
    chips = ["2100 张离线词卡", "SM-2 间隔重复", "系统离线 TTS", "CSV/Anki 导入", "双窗口看板", "零权限零收集"]
    cf = font(30, 600)
    cx, cy = lx, 906
    ch_h = 68
    for chip in chips:
        cw, _ = text_size(d, chip, cf)
        cw += 56
        if cx + cw > 1210:
            cx = lx
            cy += 90
        pill(d, (cx, cy, cx + cw, cy + ch_h), fill=(255, 255, 255, 236),
             outline=(214, 205, 188, 255), width=2, radius=ch_h // 2)
        draw_center(d, cx + cw / 2, cy + ch_h / 2 + 1, chip, cf, INK)
        cx += cw + 22

    d.text((lx, 1218), "开源免费 · 无广告 · 无账号 · 数据不出设备",
           font=font(32, 600), fill=INK2)
    d.text((lx, 1306), "github.com/Boulea7/wordspace-xr  ·  Apache-2.0 开源  ·  简体中文 / English",
           font=font(28, 400), fill=INK3)

    # Right: decorative rings + study card.
    ring_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    rd = ImageDraw.Draw(ring_layer)
    rcx, rcy = 1830, 668
    for r, a, wdt in ((560, 26, 6), (470, 34, 4), (380, 22, 3)):
        rd.ellipse((rcx - r, rcy - r, rcx + r, rcy + r), outline=CLAY + (a,), width=wdt)
    canvas.alpha_composite(ring_layer)

    card_box = (1258, 246, 2402, 1066)
    draw_study_card(canvas, card_box, s=1.02)

    cap_f = font(34, 600)
    cap = "双面玻璃卡 · 翻面评级"
    cw, _ = text_size(d, cap, cap_f)
    pill(d, (1258, 1096, 1258 + int(cw + 64), 1168), fill=INK + (238,), radius=36)
    draw_center(d, 1258 + int(cw + 64) / 2, 1133, cap, cap_f, INK_ON_DARK)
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
# Detail feature frames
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


def render_detail_1() -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 1, "一张卡，记住一个单词", "Two-sided spatial word card")
    # Hero study card.
    draw_study_card(canvas, (220, 350, 1500, 1290), s=1.12)
    # Right selling-point rows.
    rows = [
        ("speaker", "系统离线 TTS", "单词自动朗读，语速 0.8 / 1.0 / 1.2× 可调", CLAY_SOFT_BG, CLAY_STRONG),
        ("cardflip", "双面玻璃卡", "绕轴翻面，开启减少动效时改为淡入", GREEN_SOFT_BG, GREEN_STRONG),
        ("grades", "四档评级", "重来 / 困难 / 良好 / 简单，间隔实时预览", AMBER_SOFT_BG, AMBER_STRONG),
    ]
    ry = 360
    for glyph, title, sub, bg, ink in rows:
        box = (1560, ry, 2450, ry + 268)
        glass_card(canvas, box, 36)
        d = ImageDraw.Draw(canvas)
        icon_tile(canvas, (1600, ry + 74, 1724, ry + 198), 30, bg, glyph, ink)
        d.text((1768, ry + 52), title, font=font(46, 700), fill=INK)
        draw_block(d, sub, (1768, ry + 128), font(29, 400), INK3, max_width=620, line_gap=8)
        ry += 308
    pill_text(canvas, 2005, 1300, "首启选词，30 秒内见到第一张卡", font(32, 700),
              pad_x=34, h=76, bg=CLAY, text_fill=WHITE)
    detail_footer(canvas)
    return canvas.convert("RGB")


def render_detail_2() -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 2, "三步开始今天的学习", "Onboarding · Study · Grade")
    panels = [
        ("books", "选择词库", "CET-4 核心 1000 · CET-6 核心 800 · 日常高频 300；也可直接导入自己的词表", CLAY),
        ("cardflip", "学习翻面", "单词、音标、词性、释义与离线发音；卡片不自动消失，按自己的节奏翻面", GREEN_STRONG),
        ("grades", "四档评级", "SM-2 实时计算下次间隔；一张卡两次「重来」自动进入错词本", AMBER_STRONG),
    ]
    xs = [(175, 865), (935, 1625), (1695, 2385)]
    y0, y1 = 400, 1230
    d = ImageDraw.Draw(canvas)
    for i, ((x0, x1), (glyph, title, body, accent)) in enumerate(zip(xs, panels)):
        glass_card(canvas, (x0, y0, x1, y1), 48)
        d = ImageDraw.Draw(canvas)
        draw_center(d, (x0 + x1) / 2, 520, f"0{i + 1}", font(118, 700), accent + (255,))
        icon_tile(canvas, ((x0 + x1) / 2 - 78, 600, (x0 + x1) / 2 + 78, 756), 34,
                  (248, 245, 238), glyph, accent)
        draw_center(d, (x0 + x1) / 2, 872, title, font(52, 700), INK)
        draw_block(d, body, (x0 + 56, 952), font(31, 400), INK2,
                   max_width=(x1 - x0 - 112), line_gap=12)
    for ax in (899, 1659):
        draw_arrow(d, (ax - 26, 815), (ax + 26, 815), CLAY, width=9, head=24)
    draw_center(d, W / 2, 1292, "首启引导：欢迎 → 选择词库 → 每日新词量 → 第一张卡",
                font(34, 500), INK3)
    detail_footer(canvas)
    return canvas.convert("RGB")


def render_detail_3() -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 3, "主窗口 + 实时统计看板", "Two windows, one shared state")
    d = ImageDraw.Draw(canvas)

    # ---- Main window mock (left) ----
    mx0, my0, mx1, my1 = 110, 340, 1500, 1290
    glass_card(canvas, (mx0, my0, mx1, my1), 44)
    d = ImageDraw.Draw(canvas)
    tabs = ["今日", "词库", "错词本", "统计", "设置"]
    tx0, ty = mx0 + 60, my0 + 56
    tw = (mx1 - mx0 - 120 - 4 * 16) // 5
    for i, t in enumerate(tabs):
        bx0 = tx0 + i * (tw + 16)
        active = i == 0
        pill(d, (bx0, ty, bx0 + tw, ty + 72),
             fill=INK if active else (255, 255, 255, 210),
             outline=None if active else (214, 205, 188, 255), width=2, radius=36)
        draw_center(d, bx0 + tw / 2, ty + 37, t, font(32, 700),
                     INK_ON_DARK if active else INK2)

    d.text((mx0 + 60, my0 + 168), "今日学习", font=font(54, 700), fill=INK)
    # KPI mini cards.
    k1 = (mx0 + 60, my0 + 250, mx0 + 660, my0 + 452)
    k2 = (mx0 + 690, my0 + 250, mx1 - 60, my0 + 452)
    for kbox, label, value, vcol in (
        (k1, "今日已评级", "12", CLAY),
        (k2, "连续学习", "7 天", INK),
    ):
        glass_card(canvas, kbox, 28, top=(250, 247, 240, 255), bottom=(248, 244, 236, 255), shadow=False, rim=False)
        d = ImageDraw.Draw(canvas)
        d.text((kbox[0] + 34, kbox[1] + 26), label, font=font(28, 500), fill=INK3)
        d.text((kbox[0] + 30, kbox[1] + 78), value, font=font(92, 700), fill=vcol)
    # Progress.
    py = my0 + 520
    d.text((mx0 + 60, py), "今日进度 12 / 20", font=font(30, 600), fill=INK2)
    track = (mx0 + 60, py + 56, mx1 - 60, py + 92)
    pill(d, track, fill=TRACK, radius=18)
    pill(d, (track[0], track[1], track[0] + int((track[2] - track[0]) * 0.6), track[3]),
         fill=CLAY, radius=18)
    # CTA.
    cta = (mx0 + 60, my0 + 700, mx0 + 660, my0 + 800)
    pill(d, cta, fill=INK, radius=50)
    draw_center(d, (cta[0] + cta[2]) / 2, (cta[1] + cta[3]) / 2 + 1, "开始学习",
                font(40, 700), INK_ON_DARK)
    d.text((mx0 + 720, my0 + 724), "下一张：create", font=font(32, 500), fill=INK3)
    # Tab hint at bottom.
    d.text((mx0 + 60, my1 - 70), "五个主页面 · 前导 TabBar 单一导航", font=font(28, 400), fill=INK3)

    # ---- Stats board window mock (right, tall) ----
    bx0, by0, bx1, by1 = 1660, 360, 2400, 1290
    glass_card(canvas, (bx0, by0, bx1, by1), 40, rim_width=5)
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle((bx0 + 3, by0 + 3, bx1 - 3, by1 - 3), radius=37,
                        outline=CLAY + (150,), width=3)
    d.text((bx0 + 52, by0 + 44), "实时学习看板", font=font(44, 700), fill=INK)
    d.text((bx0 + 54, by0 + 108), "LIVE STUDY BOARD", font=font(24, 600), fill=CLAY_STRONG)
    d.text((bx0 + 48, by0 + 160), "12", font=font(118, 700), fill=CLAY)
    d.text((bx0 + 54, by0 + 300), "今日评级", font=font(30, 500), fill=INK3)
    pill(d, (bx0 + 52, by0 + 352, bx0 + 300, by0 + 416), fill=CLAY_SOFT_BG, radius=32)
    draw_center(d, bx0 + 176, by0 + 385, "连续 7 天", font(28, 700), CLAY_STRONG)

    # Grade distribution bars.
    # Grade distribution bars — colors match StatsScreen/StatsBoardWindow gradeColor
    # (DangerInk/WarnInk/AccentSurface=INK/OOkInk), not the soft tile backgrounds.
    dist = [("重来", 2, ROSE_STRONG), ("困难", 4, AMBER_STRONG),
            ("良好", 3, INK), ("简单", 3, GREEN_STRONG)]
    gy = by0 + 452
    for label, val, col in dist:
        d.text((bx0 + 52, gy - 4), label, font=font(26, 600), fill=INK2)
        t0 = bx0 + 150
        t1 = bx1 - 52
        pill(d, (t0, gy, t1, gy + 30), fill=TRACK, radius=15)
        fw = int((t1 - t0) * val / 12)
        pill(d, (t0, gy, t0 + max(30, fw), gy + 30), fill=col, radius=15)
        d.text((t1 - 34, gy - 2), str(val), font=font(26, 700), fill=INK2)
        gy += 58

    # Last-7 bars.
    base_y = by1 - 78
    vals = [8, 14, 6, 20, 16, 22, 12]
    days = ["一", "二", "三", "四", "五", "六", "日"]
    chart_x0 = bx0 + 70
    slot = (bx1 - bx0 - 140) / 7
    maxh = 150
    for i, v in enumerate(vals):
        bh = int(maxh * v / 22)
        cx = chart_x0 + i * slot + slot / 2
        # StatsBoardWindow 的 MiniBarChart 用默认 ChartFill=INK 统一柱色（无当日高亮）。
        col = INK
        pill(d, (cx - 26, base_y - bh, cx + 26, base_y), fill=col, radius=14)
        draw_center(d, cx, base_y + 34, days[i], font(26, 500), INK3)

    # ---- Sync connector ----
    pill_text(canvas, 1580, 700, "状态实时同步", font(26, 700), pad_x=26, h=60,
              bg=(255, 255, 255, 245), outline=CLAY + (180,), width=2, text_fill=CLAY_STRONG)
    d = ImageDraw.Draw(canvas)
    draw_dashed_h(d, 1500, 1660, 792, CLAY + (200,), width=6)
    d.ellipse((1492, 784, 1508, 800), fill=CLAY)
    d.ellipse((1652, 784, 1668, 800), fill=CLAY)
    detail_footer(canvas)
    return canvas.convert("RGB")


def render_detail_4() -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 4, "导入你自己的词表", "CSV / TSV / Anki plain-text import")
    d = ImageDraw.Draw(canvas)

    # ---- Preview table card ----
    tx0, ty0, tx1, ty1 = 110, 340, 1620, 1290
    glass_card(canvas, (tx0, ty0, tx1, ty1), 44)
    d = ImageDraw.Draw(canvas)
    d.text((tx0 + 60, ty0 + 48), "导入预览", font=font(52, 700), fill=INK)
    pill_text(canvas, tx1 - 220, ty0 + 80, "wordlist.csv", font(28, 600),
              pad_x=26, h=58, bg=CLAY_SOFT_BG, text_fill=CLAY_STRONG)
    chips = ["CSV", "UTF-8", "Tab 分隔", "表头自动映射"]
    cx = tx0 + 60
    for c in chips:
        f = font(26, 600)
        cw, _ = text_size(d, c, f)
        box = (cx, ty0 + 140, cx + int(cw + 48), ty0 + 196)
        pill(d, box, fill=(255, 255, 255, 220), outline=(214, 205, 188, 255), width=2, radius=28)
        draw_center(d, (box[0] + box[2]) / 2, (box[1] + box[3]) / 2 + 1, c, f, INK2)
        cx = box[2] + 18

    # Table columns.
    cols = [(tx0 + 60, tx0 + 330), (tx0 + 350, tx0 + 660), (tx0 + 680, tx0 + 790),
            (tx0 + 810, tx1 - 60)]
    head_y = ty0 + 250
    heads = ["单词", "音标", "词性", "中文释义"]
    hf = font(28, 700)
    for (cx0, cx1), h in zip(cols, heads):
        d.text((cx0, head_y), h, font=hf, fill=INK3)
    d.line([(tx0 + 60, head_y + 52), (tx1 - 60, head_y + 52)], fill=(94, 82, 64, 50), width=2)
    ry = head_y + 86
    wf = font(38, 700)
    pf = font(29, 500)
    mf = font(33, 400)
    for i, (word, phon, pos, meaning) in enumerate(IMPORT_ROWS):
        if i % 2 == 0:
            d.rounded_rectangle((tx0 + 40, ry - 14, tx1 - 40, ry + 78), radius=18,
                                fill=(250, 247, 240, 160))
        d.text((cols[0][0], ry), word, font=wf, fill=INK)
        d.text((cols[1][0], ry + 8), phon, font=pf, fill=INK3)
        d.text((cols[2][0], ry + 6), pos, font=font(30, 700), fill=CLAY_STRONG)
        d.text((cols[3][0], ry + 6), meaning, font=mf, fill=INK2)
        d.line([(tx0 + 60, ry + 92), (tx1 - 60, ry + 92)], fill=(94, 82, 64, 26), width=1)
        ry += 104
    d.text((tx0 + 60, ty1 - 64), "含 example 列时，卡片背面自动展示中英例句；内置词库无例句",
           font=font(27, 400), fill=INK3)

    # ---- Detection panel ----
    dx0, dy0, dx1, dy1 = 1680, 340, 2450, 1290
    glass_card(canvas, (dx0, dy0, dx1, dy1), 44)
    d = ImageDraw.Draw(canvas)
    d.text((dx0 + 60, dy0 + 48), "解析检测", font=font(44, 700), fill=INK)
    stats = [("总行数", "2000", INK), ("可导入", "1986", GREEN_STRONG),
             ("无效行", "4", AMBER_STRONG), ("文件内重复", "10", CLAY_STRONG)]
    sy = dy0 + 150
    for label, value, vcol in stats:
        d.text((dx0 + 60, sy), label, font=font(30, 500), fill=INK3)
        vf = font(56, 700)
        vw, _ = text_size(d, value, vf)
        d.text((dx1 - 60 - vw, sy - 14), value, font=vf, fill=vcol)
        d.line([(dx0 + 60, sy + 78), (dx1 - 60, sy + 78)], fill=(94, 82, 64, 30), width=2)
        sy += 132
    for i, c in enumerate(["GBK 编码自动识别", "Anki Notes 纯文本"]):
        box = (dx0 + 60, dy0 + 688 + i * 78, dx1 - 60, dy0 + 744 + i * 78)
        pill(d, box, fill=GREEN_SOFT_BG if i == 0 else CLAY_SOFT_BG, radius=30)
        draw_center(d, (box[0] + box[2]) / 2, (box[1] + box[3]) / 2 + 1, c,
                    font(30, 700), GREEN_STRONG if i == 0 else CLAY_STRONG)
    cta = (dx0 + 60, dy1 - 104, dx1 - 60, dy1 - 36)
    pill(d, cta, fill=CLAY, radius=38)
    draw_center(d, (cta[0] + cta[2]) / 2, (cta[1] + cta[3]) / 2 + 1, "确认导入为新词库",
                font(34, 700), WHITE)
    detail_footer(canvas)
    return canvas.convert("RGB")


def _draw_mini_bars(
    d: ImageDraw.ImageDraw,
    x0: int, x1: int, base_y: int, max_h: int,
    values: list[int], days: list[str],
    color, bar_w: int, radius: int,
) -> None:
    """MiniBarChart 同构 mock：柱按最大值归一化、圆角柱 + 下方星期标签（无柱顶数值）。"""
    slot = (x1 - x0) / len(values)
    max_v = max(values) or 1
    for i, v in enumerate(values):
        bh = max(8, int(max_h * v / max_v))
        cx = x0 + i * slot + slot / 2
        pill(d, (int(cx - bar_w / 2), base_y - bh, int(cx + bar_w / 2), base_y),
             fill=color, radius=radius)
        draw_center(d, cx, base_y + 34, days[i], font(26, 500), INK3)
    d.line([(x0 - 30, base_y), (x1 + 30, base_y)], fill=(94, 82, 64, 50), width=2)


def render_detail_5() -> Image.Image:
    # 与 app 内 StatsScreen.kt 的真实统计集一一对应（第二轮评审 ship#4）：
    # 打开看板主按钮 → 四个 StatTile（连续天数/累计学习卡片/累计评级/近 30 天保持率）
    # → 评级分布堆叠条 + 四档图例 → 近 7 天柱状 → 未来 7 天到期预测 → 词库进度。
    # 不绘制代码中尚不存在的 18 周日历 / 30 天柱状（那是 SPEC 目标，不是本构建功能）。
    canvas = new_canvas(W, H)
    detail_header(canvas, 5, "统计页：复习数据一眼看清",
                  "Statistics · retention · 7-day forecast · deck progress")
    d = ImageDraw.Draw(canvas)

    # ---- 主 CTA：在独立窗口打开看板（StatsScreen 顶部 PRIMARY INK 全宽按钮）----
    cta = (110, 322, 2450, 404)
    pill(d, cta, fill=INK, radius=41)
    cta_text = "在独立窗口打开实时看板"
    cf = font(38, 700)
    ctw, _ = text_size(d, cta_text, cf)
    icon_cx = 1280 - ctw / 2 - 44
    icon_cy = 363
    d.rounded_rectangle((icon_cx - 24, icon_cy - 17, icon_cx + 24, icon_cy + 13),
                        radius=6, outline=INK_ON_DARK, width=5)
    d.line([(icon_cx, icon_cy + 13), (icon_cx, icon_cy + 23)], fill=INK_ON_DARK, width=5)
    d.line([(icon_cx - 12, icon_cy + 25), (icon_cx + 12, icon_cy + 25)],
           fill=INK_ON_DARK, width=5)
    draw_center(d, 1280 + 22, 364, cta_text, cf, INK_ON_DARK)

    # ---- 四个 KPI StatTile（数值色与 StatTile 一致：TextPrimary=INK）----
    kpis = [
        ("连续学习（天）", "7"),
        ("累计学习卡片", "486"),
        ("累计评级", "3,860"),
        ("近 30 天保持率", "86%"),
    ]
    tile_w, gap = 567, 24
    kx0 = 110
    ky0, ky1 = 430, 632
    for i, (label, value) in enumerate(kpis):
        x = kx0 + i * (tile_w + gap)
        glass_card(canvas, (x, ky0, x + tile_w, ky1), 36)
        d = ImageDraw.Draw(canvas)
        d.text((x + 40, ky0 + 30), label, font=font(28, 500), fill=INK3)
        d.text((x + 36, ky0 + 78), value, font=font(82, 700), fill=INK)
    d.text((110, 650), "近 30 天复习中未评「重来」的比例 · 样本 1,240 次评级",
           font=font(27, 400), fill=INK3)

    # ---- 左列上：评级分布（堆叠条 + 四档图例，颜色与 gradeColor 同源）----
    gd = (110, 712, 1500, 982)
    glass_card(canvas, gd, 40)
    d = ImageDraw.Draw(canvas)
    d.text((170, 752), "评级分布", font=font(40, 700), fill=INK)
    dist = [("重来", 482, ROSE_STRONG), ("困难", 1004, AMBER_STRONG),
            ("良好", 1621, INK), ("简单", 753, GREEN_STRONG)]
    total = sum(v for _, v, _ in dist)
    bar_x0, bar_x1, bar_y, bar_h = 170, 1440, 842, 34
    seg_gap = 5
    avail = (bar_x1 - bar_x0) - seg_gap * (len(dist) - 1)
    cx = bar_x0
    for label, count, col in dist:
        sw = int(avail * count / total)
        pill(d, (cx, bar_y, cx + sw, bar_y + bar_h), fill=col, radius=17)
        cx += sw + seg_gap
    ly = 912
    for i, (label, count, col) in enumerate(dist):
        lx = 170 + i * 330
        d.ellipse((lx, ly, lx + 20, ly + 20), fill=col)
        d.text((lx + 32, ly - 3), f"{label} {count}", font=font(26, 600), fill=INK2)

    # ---- 左列下：近 7 天评级（MiniBarChart 默认 ChartFill=INK）----
    l7 = (110, 1002, 1500, 1300)
    glass_card(canvas, l7, 40)
    d = ImageDraw.Draw(canvas)
    d.text((170, 1042), "近 7 天评级", font=font(40, 700), fill=INK)
    _draw_mini_bars(
        d, 200, 1410, 1228, 130,
        [8, 14, 6, 20, 16, 22, 12],
        ["一", "二", "三", "四", "五", "六", "日"],
        INK, bar_w=56, radius=16,
    )

    # ---- 右列上：未来 7 天到期预测（MiniBarChart barColor=AccentSurface=INK）----
    fc = (1540, 712, 2450, 1002)
    glass_card(canvas, fc, 40)
    d = ImageDraw.Draw(canvas)
    d.text((1600, 752), "未来 7 天到期预测", font=font(36, 700), fill=INK)
    _draw_mini_bars(
        d, 1610, 2380, 932, 118,
        [18, 24, 12, 30, 22, 16, 9],
        ["一", "二", "三", "四", "五", "六", "日"],
        INK, bar_w=44, radius=14,
    )

    # ---- 右列下：词库进度（名称 + 已学/到期行 + ChartTrack/ChartFill 进度条）----
    dp = (1540, 1022, 2450, 1300)
    glass_card(canvas, dp, 40)
    d = ImageDraw.Draw(canvas)
    d.text((1600, 1058), "词库进度", font=font(38, 700), fill=INK)
    decks = [
        ("CET-4 核心词", "已学 820/1000 · 到期 36", 0.82),
        ("CET-6 核心词", "已学 540/800 · 到期 28", 0.675),
        ("日常高频 300", "已学 210/300 · 到期 12", 0.70),
    ]
    ry = 1112
    for name, line, frac in decks:
        d.text((1600, ry), name, font=font(27, 700), fill=INK)
        lf = font(22, 400)
        lw, _ = text_size(d, line, lf)
        d.text((2390 - lw, ry + 3), line, font=lf, fill=INK3)
        track = (1600, ry + 36, 2390, ry + 48)
        pill(d, track, fill=TRACK, radius=6)
        pill(d, (track[0], track[1], track[0] + int((track[2] - track[0]) * frac), track[3]),
             fill=INK, radius=6)
        ry += 62

    detail_footer(canvas)
    return canvas.convert("RGB")


def render_detail_6() -> Image.Image:
    canvas = new_canvas(W, H)
    detail_header(canvas, 6, "离线、零权限、为空间而生", "Offline · zero permissions · accessible")
    tiles = [
        ("shield", GREEN_SOFT_BG, GREEN_STRONG, "零权限声明",
         "Manifest 无任何 uses-permission，合并 APK 无 INTERNET"),
        ("cloudoff", CLAY_SOFT_BG, CLAY_STRONG, "完全离线",
         "无网络请求、无统计 SDK、无登录账号，TTS 由系统引擎提供"),
        ("lock", GREEN_SOFT_BG, GREEN_STRONG, "数据只在本机",
         "私有目录原子写入加 .bak 备份，设置内可一键清空全部数据"),
        ("eye", AMBER_SOFT_BG, AMBER_STRONG, "双语与无障碍",
         "中英即时切换、三档字号、减少透明度与动效、60dp 热区"),
    ]
    xs = [110, 702, 1294, 1886]
    for x, (glyph, bg, ink, title, body) in zip(xs, tiles):
        box = (x, 380, x + 564, 1040)
        glass_card(canvas, box, 40)
        d = ImageDraw.Draw(canvas)
        icon_tile(canvas, (x + 207, 470, x + 357, 620), 36, bg, glyph, ink)
        draw_center(d, x + 282, 742, title, font(42, 700), INK)
        draw_block(d, body, (x + 52, 812), font(29, 400), INK2, max_width=460, line_gap=12)

    # Attribution band.
    band = (110, 1080, 2450, 1290)
    glass_card(canvas, band, 44)
    d = ImageDraw.Draw(canvas)
    swatches = [PAPER_DEEP, INK, CLAY, GREEN, AMBER]
    for i, col in enumerate(swatches):
        x = 170 + i * 84
        d.rounded_rectangle((x, 1153, x + 64, 1217), radius=16, fill=col,
                            outline=(94, 82, 64, 60), width=2)
    d.text((620, 1116), "白瓷液态玻璃 v1 设计语言 · 与应用内令牌同源", font=font(38, 700), fill=INK)
    d.text((620, 1196), "应用代码 Apache-2.0  ·  内置词库 ECDICT (MIT) © skywind3000 / Linwei",
           font=font(30, 500), fill=INK2)
    pill(d, (2020, 1146, 2390, 1226), fill=INK, radius=40)
    draw_center(d, 2205, 1187, "开源 · 可二次开发", font(34, 700), INK_ON_DARK)
    detail_footer(canvas)
    return canvas.convert("RGB")


DETAIL_BUILDERS = [render_detail_1, render_detail_2, render_detail_3,
                   render_detail_4, render_detail_5, render_detail_6]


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


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate WordSpace store JPG materials.")
    parser.add_argument("--root", type=Path, default=ROOT)
    parser.add_argument("--out-dir", type=Path, default=None)
    args = parser.parse_args(argv)
    root = args.root.resolve()
    out_dir = (args.out_dir or (root / "store")).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)

    if not FONT_PATH.is_file():
        print(f"ERROR: bundled font missing: {FONT_PATH}", file=sys.stderr)
        return 2

    jobs: list[tuple[str, Image.Image, tuple[int, int], int]] = []
    icon = render_icon()
    jobs.append(("icon-1024.jpg", icon, (SQUARE, SQUARE), ICON_MAX))
    jobs.append(("poster-2560x1440.jpg", render_wide_poster(), (W, H), POSTER_MAX))
    jobs.append(("square-poster-1024.jpg", render_square(icon), (SQUARE, SQUARE), POSTER_MAX))
    for i, builder in enumerate(DETAIL_BUILDERS, 1):
        jobs.append((f"detail-{i}.jpg", builder(), (W, H), POSTER_MAX))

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
    print("Store asset pipeline complete." if ok else "ERROR: one or more assets failed verification.")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
