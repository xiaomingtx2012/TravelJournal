"""生成桌面版图标：build/icon.png + build/icon.ico

同一套「票根」母题，按尺寸分两档细节：
  16/24/32 → 粗笔画简化版（去掉细线，只留色块）
  48+      → 完整版
ICO 手工拼装，内嵌 PNG，Vista 以上通用。
"""
from PIL import Image, ImageDraw, ImageFilter
import io
import os
import struct

S = 2048


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def gradient(size, c1, c2):
    img = Image.new('RGB', (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            t = (x * 0.45 + y * 0.55) / size
            px[x, y] = lerp(c1, c2, t)
    return img


def rounded_mask(size, radius):
    m = Image.new('L', (size, size), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
    return m


def render(small=False):
    bg = gradient(S, (86, 176, 255), (10, 92, 214)).convert('RGBA')

    glow = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse([-S * 0.35, -S * 0.5, S * 0.75, S * 0.55], fill=(255, 255, 255, 70))
    bg = Image.alpha_composite(bg, glow.filter(ImageFilter.GaussianBlur(S * 0.09)))

    shade = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(shade).ellipse([S * 0.35, S * 0.45, S * 1.5, S * 1.55], fill=(4, 30, 78, 60))
    bg = Image.alpha_composite(bg, shade.filter(ImageFilter.GaussianBlur(S * 0.12)))

    # 票面几何：全部按票自身宽高取相对值
    tw, th = (1460, 910) if small else (1196, 762)
    left = (S - tw) / 2
    top = (S - th) / 2
    right, bottom = left + tw, top + th
    radius = 0.075 if small else 0.055
    stub = 0.24          # 副票占总宽比例
    stub_x = right - tw * stub

    ticket = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    td = ImageDraw.Draw(ticket)
    td.rounded_rectangle([left, top, right, bottom], radius=th * radius, fill=(255, 255, 255, 255))

    notch = th * (0.055 if small else 0.04)
    td.ellipse([stub_x - notch, top - notch, stub_x + notch, top + notch], fill=(0, 0, 0, 0))
    td.ellipse([stub_x - notch, bottom - notch, stub_x + notch, bottom + notch], fill=(0, 0, 0, 0))

    def X(f):   # 主券区（不含副票）的相对横坐标
        return left + (tw - tw * stub) * f

    def Y(f):
        return top + th * f

    def bar(x0, x1, y0, y1, color, r=0.5):
        td.rounded_rectangle([x0, y0, x1, y1], radius=(y1 - y0) * r, fill=color)

    ink = (24, 34, 50, 255)
    blue = (10, 132, 255, 255)
    grey = (170, 186, 206, 255)
    pale = (208, 219, 232, 255)

    if small:
        # 只留三块：标题、副标题、条码
        bar(X(0.09), X(0.58), Y(0.20), Y(0.36), ink, 0.4)
        bar(X(0.09), X(0.44), Y(0.45), Y(0.57), grey, 0.5)
        bx = X(0.09)
        for w in (0.035, 0.055, 0.03, 0.065, 0.035):
            td.rectangle([bx, Y(0.66), bx + tw * w, Y(0.84)], fill=ink)
            bx += tw * (w + 0.028)
        # 撕线：小尺寸用实线，虚线会糊掉
        td.rounded_rectangle([stub_x - th * 0.008, Y(0.12), stub_x + th * 0.008, Y(0.88)],
                             radius=th * 0.008, fill=(196, 210, 228, 255))
    else:
        bar(X(0.06), X(0.21), Y(0.13), Y(0.175), blue, 0.5)
        bar(X(0.06), X(0.46), Y(0.245), Y(0.355), ink, 0.35)
        bar(X(0.06), X(0.31), Y(0.405), Y(0.445), grey, 0.5)
        bar(X(0.06), X(0.24), Y(0.48), Y(0.52), pale, 0.5)
        # 条码
        bx = X(0.06)
        for w in (0.012, 0.007, 0.019, 0.007, 0.026, 0.007, 0.012, 0.021, 0.007, 0.016, 0.026, 0.007, 0.012, 0.019, 0.007):
            if bx > stub_x - notch:
                break
            td.rectangle([bx, Y(0.66), bx + tw * w, Y(0.86)], fill=(38, 48, 66, 235))
            bx += tw * (w + 0.016)
        # 撕线：虚线
        y = Y(0.12)
        while y < Y(0.84):
            td.rounded_rectangle([stub_x - th * 0.007, y, stub_x + th * 0.007, y + th * 0.045],
                                 radius=th * 0.007, fill=(190, 205, 224, 255))
            y += th * 0.085
        # 副票上的短记号
        sx = stub_x + tw * stub * 0.22
        sw = tw * stub * 0.56
        for f, col in ((0.30, (10, 132, 255, 255)), (0.42, (206, 217, 231, 255)), (0.52, (206, 217, 231, 255))):
            td.rounded_rectangle([sx, Y(f), sx + sw, Y(f) + th * 0.035], radius=th * 0.018, fill=col)

    ticket = ticket.rotate(-4 if small else -7, resample=Image.BICUBIC, center=(S // 2, S // 2))

    shadow = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    shadow.paste((6, 32, 78, 120), (0, 0), ticket.split()[3])
    shadow = shadow.filter(ImageFilter.GaussianBlur(44)).transform(shadow.size, Image.AFFINE, (1, 0, 0, 0, 1, 32))
    bg = Image.alpha_composite(bg, shadow)
    bg = Image.alpha_composite(bg, ticket)

    bg.putalpha(rounded_mask(S, 452))
    return bg


def png_bytes(img):
    buf = io.BytesIO()
    img.save(buf, format='PNG')
    return buf.getvalue()


def write_ico(path, entries):
    blobs = [(s, png_bytes(im)) for s, im in entries]
    header = struct.pack('<HHH', 0, 1, len(blobs))
    offset = 6 + 16 * len(blobs)
    dirs = b''
    for size, blob in blobs:
        dim = 0 if size >= 256 else size
        dirs += struct.pack('<BBBBHHII', dim, dim, 0, 0, 1, 32, len(blob), offset)
        offset += len(blob)
    with open(path, 'wb') as f:
        f.write(header + dirs + b''.join(b for _, b in blobs))


big = render(False).resize((1024, 1024), Image.LANCZOS)
small_img = render(True)

os.makedirs('build', exist_ok=True)
big.save('build/icon.png')
small_img.resize((512, 512), Image.LANCZOS).save('build/icon-small.png')

# NSIS 只吃 BMP 格式的 ico，单独导一份给安装包用
big.save('build/icon-nsis.ico', sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (96, 96), (128, 128)])

entries = [(s, small_img.resize((s, s), Image.LANCZOS)) for s in (16, 24, 32)]
entries += [(s, big.resize((s, s), Image.LANCZOS)) for s in (48, 64, 128, 256)]
write_ico('build/icon.ico', entries)
print('icon ok')
