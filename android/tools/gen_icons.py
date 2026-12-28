#!/usr/bin/env python3
"""生成 AIDO 科技日程的启动图标（各密度 PNG）。"""
from PIL import Image, ImageDraw
import os, math

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RES = os.path.join(ROOT, "app", "src", "main", "res")

S = 1024


def gradient(size, c1, c2):
    img = Image.new("RGB", (size, size), c1)
    px = img.load()
    for y in range(size):
        t = y / (size - 1)
        r = int(c1[0] + (c2[0] - c1[0]) * t)
        g = int(c1[1] + (c2[1] - c1[1]) * t)
        b = int(c1[2] + (c2[2] - c1[2]) * t)
        for x in range(size):
            px[x, y] = (r, g, b)
    return img


def rounded_mask(size, radius):
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
    return m


def build(round_icon=False):
    bg = gradient(S, (11, 22, 32), (6, 13, 20))
    if not round_icon:
        mask = rounded_mask(S, 190)
    else:
        mask = Image.new("L", (S, S), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, S - 1, S - 1], fill=255)
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    img.paste(bg, (0, 0), mask)

    d = ImageDraw.Draw(img)
    cyan = (34, 211, 238, 255)
    dim = (34, 211, 238, 60)

    # 日历外框
    box = [232, 268, 792, 780]
    d.rounded_rectangle(box, radius=40, outline=cyan, width=14)
    # 顶部横条（日历头）
    d.rounded_rectangle([232, 268, 792, 372], radius=40, fill=(34, 211, 238, 34))
    d.line([232, 372, 792, 372], fill=cyan, width=10)
    # 装订钉
    d.rounded_rectangle([352, 208, 392, 300], radius=20, fill=cyan)
    d.rounded_rectangle([632, 208, 672, 300], radius=20, fill=cyan)
    # 日期点阵
    for row in range(2):
        for col in range(3):
            cx = 372 + col * 140
            cy = 470 + row * 150
            d.rounded_rectangle([cx - 26, cy - 26, cx + 26, cy + 26], radius=12, fill=dim)
    # 高亮当日
    d.rounded_rectangle([506, 594, 558, 646], radius=12, fill=cyan)

    # 右上角信号弧（科技感）
    for i, r in enumerate((300, 240, 180)):
        bbox = [S - r - 70, 70 - 0, S + r - 70, 70 + 2 * r]
        d.arc(bbox, start=200, end=270, fill=(34, 211, 238, 40 + i * 30), width=12)

    return img


def main():
    os.makedirs(RES, exist_ok=True)
    sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    base = build(False)
    base_round = build(True)
    for dens, px in sizes.items():
        out = os.path.join(RES, "mipmap-" + dens)
        os.makedirs(out, exist_ok=True)
        base.resize((px, px), Image.LANCZOS).save(os.path.join(out, "ic_launcher.png"))
        base_round.resize((px, px), Image.LANCZOS).save(os.path.join(out, "ic_launcher_round.png"))
    print("icons generated")


if __name__ == "__main__":
    main()
