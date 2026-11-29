#!/usr/bin/env python3
"""生成「行程足迹」自适应图标 + 各密度回退 PNG + 单色层。

设计：蓝紫渐变底 + 居中定位针 + 一条由大渐小的足迹点链。
点链既表示「走过的路」，也暗示「路还在延伸」。
"""
import io, os
import cairosvg
from PIL import Image, ImageDraw

W = 512
RES = "/root/.codebuddy/artifact/TravelJournal/app/src/main/res"
OUT = "/root/.codebuddy/artifact/TravelJournal/docs/brand"

BLUE = ("#4C97FF", "#2C5CF0", "#7B3FF2")


def bg_svg():
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{W}" viewBox="0 0 {W} {W}">
<defs>
  <linearGradient id="g" x1="0.05" y1="0" x2="0.95" y2="1">
    <stop offset="0" stop-color="{BLUE[0]}"/>
    <stop offset="0.50" stop-color="{BLUE[1]}"/>
    <stop offset="1" stop-color="{BLUE[2]}"/>
  </linearGradient>
  <radialGradient id="hi" cx="0.14" cy="0.0" r="0.95">
    <stop offset="0" stop-color="#FFFFFF" stop-opacity="0.34"/>
    <stop offset="0.42" stop-color="#FFFFFF" stop-opacity="0.08"/>
    <stop offset="1" stop-color="#FFFFFF" stop-opacity="0"/>
  </radialGradient>
  <radialGradient id="halo" cx="0.76" cy="0.26" r="0.52">
    <stop offset="0" stop-color="#8FE9FF" stop-opacity="0.26"/>
    <stop offset="1" stop-color="#8FE9FF" stop-opacity="0"/>
  </radialGradient>
  <linearGradient id="deep" x1="0" y1="1" x2="0.40" y2="0.20">
    <stop offset="0" stop-color="#08183C" stop-opacity="0.46"/>
    <stop offset="0.62" stop-color="#08183C" stop-opacity="0"/>
  </linearGradient>
</defs>
<rect width="{W}" height="{W}" fill="url(#g)"/>
<rect width="{W}" height="{W}" fill="url(#halo)"/>
<rect width="{W}" height="{W}" fill="url(#hi)"/>
<rect width="{W}" height="{W}" fill="url(#deep)"/>
</svg>'''


def pin_path(cx, top, w, hole_r, hole_cy):
    r = w / 2
    cyc = top + r
    tip = top + w * 1.52
    return (f"M{cx},{top} "
            f"C{cx + r * 0.80},{top} {cx + r},{cyc - r * 0.40} {cx + r},{cyc} "
            f"C{cx + r},{cyc + r * 0.88} {cx + r * 0.30},{tip - r * 0.22} {cx},{tip} "
            f"C{cx - r * 0.30},{tip - r * 0.22} {cx - r},{cyc + r * 0.88} {cx - r},{cyc} "
            f"C{cx - r},{cyc - r * 0.40} {cx - r * 0.80},{top} {cx},{top} Z "
            f"M{cx - hole_r},{hole_cy} "
            f"a{hole_r},{hole_r} 0 1,0 {hole_r * 2},0 "
            f"a{hole_r},{hole_r} 0 1,0 {-hole_r * 2},0 Z")


def bez(p0, c1, c2, p3, t):
    u = 1 - t
    return (u ** 3 * p0[0] + 3 * u * u * t * c1[0] + 3 * u * t * t * c2[0] + t ** 3 * p3[0],
            u ** 3 * p0[1] + 3 * u * u * t * c1[1] + 3 * u * t * t * c2[1] + t ** 3 * p3[1])


P0, C1, C2, P3 = (102, 372), (178, 332), (274, 326), (416, 342)


def trail(n=11, r0=19.0, r1=10.0, t0=0.015, t1=0.965, paint="#FFFFFF"):
    out = []
    for i in range(n):
        t = t0 + (t1 - t0) * i / (n - 1)
        x, y = bez(P0, C1, C2, P3, t)
        r = r0 + (r1 - r0) * (i / (n - 1))
        out.append(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{r:.1f}" fill="{paint}"/>')
    return "".join(out)


def fg_svg(mono=False):
    paint = "#FFFFFF"
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{W}" viewBox="0 0 {W} {W}">
<g transform="translate(256,250) scale(0.92) translate(-256,-250)">
{trail(paint=paint)}
<path d="{pin_path(258, 128, 116, 29, 204)}" fill="{paint}" fill-rule="evenodd"/>
</g>
</svg>'''


def render(svg, size):
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=size, output_height=size)
    return Image.open(io.BytesIO(png)).convert("RGBA")


def squircle_mask(size, ratio=0.225):
    m = Image.new("L", (size, size), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, size - 1, size - 1), radius=int(size * ratio), fill=255)
    return m


def round_mask(size):
    m = Image.new("L", (size, size), 0)
    ImageDraw.Draw(m).ellipse((0, 0, size - 1, size - 1), fill=255)
    return m


def compose(size, fg, round_=False):
    base = render(bg_svg(), size)
    base.alpha_composite(render(fg, size))
    mask = round_mask(size) if round_ else squircle_mask(size)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(base, (0, 0), mask)
    return out


DENS = [("mdpi", 48, 108), ("hdpi", 72, 162), ("xhdpi", 96, 216),
        ("xxhdpi", 144, 324), ("xxxhdpi", 192, 432)]


def save_webp(img, path):
    """平滑的渐变 PNG 压不动，换 WebP 体积能小一个量级，画质肉眼无差。"""
    img.save(path, "WEBP", quality=93, method=6)

os.makedirs(OUT, exist_ok=True)
bg_s, fg_s, mono_s = bg_svg(), fg_svg(), fg_svg(mono=True)

for name, icon_px, layer_px in DENS:
    d = f"{RES}/mipmap-{name}"
    os.makedirs(d, exist_ok=True)
    save_webp(compose(icon_px, fg_s), f"{d}/ic_launcher.webp")
    save_webp(compose(icon_px, fg_s, round_=True), f"{d}/ic_launcher_round.webp")
    save_webp(render(bg_s, layer_px), f"{d}/ic_launcher_background.webp")
    save_webp(render(fg_s, layer_px), f"{d}/ic_launcher_foreground.webp")
    save_webp(render(mono_s, layer_px), f"{d}/ic_launcher_monochrome.webp")
    print(name, "ok")

compose(512, fg_s).save(f"{OUT}/icon-512.png", optimize=True)
# 界面内展示用：单独的位图资源，避免在 Paparazzi / 旧设备上解析 adaptive-icon XML
save_webp(compose(512, fg_s), f"{RES}/drawable-nodpi/ic_brand.webp")
compose(512, fg_s, round_=True).save(f"{OUT}/icon-512-round.png", optimize=True)
render(bg_s, 512).save(f"{OUT}/icon-background.png", optimize=True)
render(fg_s, 512).save(f"{OUT}/icon-foreground.png", optimize=True)
print("done")
