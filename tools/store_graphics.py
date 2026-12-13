#!/usr/bin/env python3
"""Store graphics for Bazaar / Myket from raw emulator screenshots (branch v0.5.0-screenshots).

usage: python3 tools/store_graphics.py <raw_shots_dir>
writes fastlane/metadata/android/fa-IR/images/phoneScreenshots/0N.jpg (1080x1920, < 1 MB)
and fastlane/metadata/android/fa-IR/images/featureGraphic.png (banner 720x288).
Needs Pillow built with libraqm (Persian shaping, RTL).
"""
import os, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONT = os.path.join(ROOT, "app/src/main/res/font")
OUT = os.path.join(ROOT, "fastlane/metadata/android/fa-IR/images")
DISPLAY = os.path.join(FONT, "lalezar_regular.ttf")
BODY = os.path.join(FONT, "vazirmatn_bold.ttf")

# Details is left out: air quality only answers from Iranian networks, so CI shots show it empty.
# (raw file, caption, sub-caption, background top, background bottom, text colour)
SHOTS = [
    ("day_home_top.png", "هوای لحظه‌ای ایستگاه شما", "از سازمان هواشناسی کشور", "#F6C65B", "#E8735A", "#1D2230"),
    ("night_home_top.png", "زیبا در روز و شب", "آسمان پویا با ماه و ستاره", "#2B3A67", "#101826", "#F4EFE6"),
    ("day_tab_compare.png", "دو پیش‌بینی کنار هم", "هواشناسی ایران و مدل خارجی", "#6CB4C9", "#2B3A67", "#FFFFFF"),
    ("day_stations_open.png", "ایستگاه‌های همهٔ استان‌ها", "جستجو با نام شهر یا استان", "#8DC07A", "#3E7A5A", "#FFFFFF"),
    ("day_map.png", "نقشهٔ ابر، بارش و رعدوبرق", "دیدبانی ایستگاه‌های سراسر کشور", "#3D2F5B", "#101826", "#F4EFE6"),
    ("day_coldest.png", "سردترین و گرم‌ترین نقطهٔ کشور", "همین حالا", "#8FD3FF", "#6CB4C9", "#1D2230"),
]
FALLBACK = {"day_tab_compare.png": "day_home_hourly.png", "day_coldest.png": "day_warmest.png"}

W, H = 1080, 1920


def gradient(w, h, top, bottom):
    t, b = Image.new("RGB", (1, 1), top).getpixel((0, 0)), Image.new("RGB", (1, 1), bottom).getpixel((0, 0))
    g = Image.new("RGB", (1, h))
    for y in range(h):
        k = y / (h - 1)
        g.putpixel((0, y), tuple(int(t[i] + (b[i] - t[i]) * k) for i in range(3)))
    return g.resize((w, h))


def rounded(img, r):
    m = Image.new("L", img.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, *img.size), r, fill=255)
    out = Image.new("RGBA", img.size)
    out.paste(img, (0, 0), m)
    return out


def text(d, xy, s, font, fill, anchor="mm"):
    d.text(xy, s, font=font, fill=fill, anchor=anchor, direction="rtl", language="fa")


def phone(raw, width):
    """Screenshot inside a dark rounded phone body."""
    shot = raw.convert("RGB")
    b = max(6, width * 18 // 820)  # bezel and corner radii scale with the phone width
    sw = width - 2 * b
    sh = int(shot.height * sw / shot.width)
    shot = rounded(shot.resize((sw, sh), Image.LANCZOS), width * 44 // 820)
    body = Image.new("RGBA", (width, sh + 2 * b), (0, 0, 0, 0))
    ImageDraw.Draw(body).rounded_rectangle((0, 0, width - 1, sh + 2 * b - 1), width * 62 // 820, fill="#0E121A")
    body.alpha_composite(shot, (b, b))
    return body


def screenshot(raw_path, cap, sub, top, bottom, ink, out_path):
    bg = gradient(W, H, top, bottom).convert("RGBA")
    d = ImageDraw.Draw(bg)
    text(d, (W // 2, 150), cap, ImageFont.truetype(DISPLAY, 84), ink)
    text(d, (W // 2, 255), sub, ImageFont.truetype(BODY, 44), ink)
    ph = phone(Image.open(raw_path), 820)
    shadow = Image.new("RGBA", bg.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((130 + 10, 360 + 24, 130 + 820 + 10, 360 + ph.height + 24), 62, fill=(0, 0, 0, 90))
    bg.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(22)))
    bg.alpha_composite(ph, (130, 360))  # phone runs off the bottom edge, like store mockups
    q = 88
    while True:
        bg.convert("RGB").save(out_path, "JPEG", quality=q, optimize=True, progressive=True)
        if os.path.getsize(out_path) < 1_000_000 or q < 50:
            break
        q -= 6


def banner(raw_dir, out_path):
    w, h = 720, 288
    bg = gradient(w, h, "#2B3A67", "#101826").convert("RGBA")
    d = ImageDraw.Draw(bg)
    # sun + cloud glyph
    d.ellipse((28, 66, 118, 156), fill="#FFD27A")
    for box in [(52, 116, 142, 186), (92, 96, 176, 182), (130, 124, 200, 188)]:
        d.ellipse(box, fill="#F4EFE6")
    d.rectangle((72, 150, 180, 188), fill="#F4EFE6")
    home = os.path.join(raw_dir, "night_home_top.png")
    if os.path.exists(home):
        ph = phone(Image.open(home), 130)
        bg.alpha_composite(ph.crop((0, 0, ph.width, min(ph.height, 250))), (218, 38))
    text(d, (692, 100), "اُرسی", ImageFont.truetype(DISPLAY, 88), "#F4EFE6", anchor="rm")
    text(d, (692, 180), "هواشناسی شهرهای کشور", ImageFont.truetype(BODY, 28), "#FFD27A", anchor="rm")
    text(d, (692, 226), "هوای لحظه‌ای · پیش‌بینی · کیفیت هوا", ImageFont.truetype(BODY, 18), "#C9D3E6", anchor="rm")
    bg.convert("RGB").save(out_path, "PNG", optimize=True)


def main():
    raw = sys.argv[1]
    shots_dir = os.path.join(OUT, "phoneScreenshots")
    os.makedirs(shots_dir, exist_ok=True)
    for i, (f, cap, sub, top, bottom, ink) in enumerate(SHOTS, 1):
        p = os.path.join(raw, f)
        if not os.path.exists(p):
            p = os.path.join(raw, FALLBACK.get(f, f))
        out = os.path.join(shots_dir, f"{i:02d}.jpg")
        screenshot(p, cap, sub, top, bottom, ink, out)
        print(out, os.path.getsize(out))
    banner(raw, os.path.join(OUT, "featureGraphic.png"))
    print("banner ok")


if __name__ == "__main__":
    main()
