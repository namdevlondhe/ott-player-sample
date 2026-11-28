#!/usr/bin/env python3
"""Draws the catalog posters into app/src/main/assets/posters.

They are abstract on purpose: no frames from the films, no logos, nothing licensed. Each poster is a gradient
with a few shapes that hint at the stream (a test card for the live simulator, rings for the bunny, and so on).

Usage:  python3 scripts/make_posters.py   (needs Pillow)
"""
import math
import os
import random

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "posters")
W, H = 640, 360


def gradient(top, bottom):
    image = Image.new("RGB", (W, H))
    draw = ImageDraw.Draw(image)
    for y in range(H):
        t = y / (H - 1)
        draw.line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(top, bottom)))
    return image


def city(seed, top, bottom, accent):
    """Towers against a dusk sky, for the science-fiction film."""
    rng = random.Random(seed)
    image = gradient(top, bottom)
    draw = ImageDraw.Draw(image)
    draw.ellipse((420, 40, 560, 180), fill=accent)
    x = 0
    while x < W:
        w = rng.randint(30, 70)
        h = rng.randint(90, 250)
        shade = tuple(max(0, c - 40) for c in bottom)
        draw.rectangle((x, H - h, x + w, H), fill=shade)
        for wy in range(H - h + 10, H - 10, 16):
            for wx in range(x + 6, x + w - 6, 12):
                if rng.random() < 0.25:
                    draw.rectangle((wx, wy, wx + 4, wy + 6), fill=accent)
        x += w + rng.randint(2, 10)
    return image


def lock(image):
    draw = ImageDraw.Draw(image)
    cx, cy = 92, 92
    draw.rounded_rectangle((cx - 34, cy - 6, cx + 34, cy + 46), 8, fill=(242, 181, 68))
    draw.arc((cx - 24, cy - 48, cx + 24, cy + 4), 180, 360, fill=(242, 181, 68), width=10)
    draw.ellipse((cx - 7, cy + 12, cx + 7, cy + 26), fill=(13, 15, 19))
    return image


def rings(top, bottom, colours):
    image = gradient(top, bottom)
    draw = ImageDraw.Draw(image)
    for i, colour in enumerate(colours):
        r = 150 - i * 30
        draw.ellipse((W * 0.62 - r, H * 0.55 - r, W * 0.62 + r, H * 0.55 + r), outline=colour, width=14)
    draw.ellipse((W * 0.62 - 20, H * 0.55 - 20, W * 0.62 + 20, H * 0.55 + 20), fill=colours[-1])
    return image


def meadow():
    image = gradient((126, 200, 235), (196, 232, 170))
    draw = ImageDraw.Draw(image)
    for i, colour in enumerate([(110, 170, 80), (86, 146, 64), (62, 120, 50)]):
        points = [(x, 250 + i * 30 + 18 * math.sin(x / 70 + i)) for x in range(0, W + 10, 10)]
        draw.polygon(points + [(W, H), (0, H)], fill=colour)
    draw.ellipse((80, 40, 170, 130), fill=(255, 236, 150))
    for x, y in [(380, 150), (470, 120), (540, 170)]:
        draw.ellipse((x, y, x + 60, y + 28), fill=(250, 250, 250))
    return image


def testcard():
    image = Image.new("RGB", (W, H), (20, 20, 20))
    draw = ImageDraw.Draw(image)
    bars = [(192, 192, 192), (192, 192, 0), (0, 192, 192), (0, 192, 0), (192, 0, 192), (192, 0, 0), (0, 0, 192)]
    bw = W / len(bars)
    for i, colour in enumerate(bars):
        draw.rectangle((i * bw, 0, (i + 1) * bw, H * 0.68), fill=colour)
    for i in range(8):
        g = round(i * 255 / 7)
        draw.rectangle((i * W / 8, H * 0.68, (i + 1) * W / 8, H * 0.8), fill=(g, g, g))
    draw.ellipse((W / 2 - 90, H / 2 - 110, W / 2 + 90, H / 2 + 70), outline=(255, 255, 255), width=6)
    return image


def channel():
    image = gradient((24, 18, 52), (8, 8, 20))
    draw = ImageDraw.Draw(image)
    cx, cy = W * 0.6, H * 0.52
    for i in range(1, 5):
        r = i * 42
        draw.arc((cx - r, cy - r, cx + r, cy + r), -50, 50, fill=(242, 181, 68), width=8)
        draw.arc((cx - r, cy - r, cx + r, cy + r), 130, 230, fill=(242, 181, 68), width=8)
    draw.ellipse((cx - 16, cy - 16, cx + 16, cy + 16), fill=(229, 72, 77))
    return image


def bipbop():
    image = gradient((20, 24, 40), (40, 20, 60))
    draw = ImageDraw.Draw(image)
    for i in range(12):
        x = 40 + i * 50
        h = 40 + (i * 37) % 180
        draw.rounded_rectangle((x, H - 60 - h, x + 30, H - 60), 6, fill=(70 + i * 12, 140, 240 - i * 10))
    draw.ellipse((470, 50, 560, 140), fill=(255, 255, 255))
    draw.ellipse((496, 76, 534, 114), fill=(20, 24, 40))
    return image


def screens():
    image = gradient((16, 40, 36), (8, 18, 16))
    draw = ImageDraw.Draw(image)
    for i, (x, y) in enumerate([(120, 70), (270, 110), (420, 60)]):
        draw.rounded_rectangle((x, y, x + 110, y + 200), 16, fill=(30, 30, 30), outline=(61, 220, 132), width=5)
        draw.rectangle((x + 12, y + 20, x + 98, y + 170), fill=(40 + i * 30, 90, 70))
    return image


def save(name, image):
    os.makedirs(OUT, exist_ok=True)
    image.convert("RGB").quantize(colors=96, method=Image.MEDIANCUT).save(os.path.join(OUT, f"{name}.png"), optimize=True)


save("tears", city(1, (40, 58, 96), (180, 98, 70), (255, 200, 110)))
save("tears-hls", city(2, (22, 44, 70), (86, 120, 150), (180, 230, 255)))
save("tears-drm", lock(city(3, (30, 20, 50), (120, 60, 90), (255, 170, 120))))
save("tears-hevc", lock(city(4, (10, 40, 50), (60, 110, 100), (150, 255, 210))))
save("bunny", meadow())
save("bipbop", bipbop())
save("testcard", testcard())
save("channel", channel())
save("screens", screens())
print("posters:", sorted(os.listdir(OUT)))
