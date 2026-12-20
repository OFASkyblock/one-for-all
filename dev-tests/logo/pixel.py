import random, sys
from PIL import Image

N = 32
out = sys.argv[1]
random.seed(7)

def hexc(h): h = h.lstrip('#'); return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)
CLEAR = (0, 0, 0, 0)
px = [[CLEAR] * N for _ in range(N)]

def put(x, y, c):
    if 0 <= x < N and 0 <= y < N: px[y][x] = c

# ---- tile: a dark stone block with a bevelled edge, corners cut like a Minecraft button
OUTLINE = hexc('#0B0C0F')
for y in range(N):
    for x in range(N):
        corner = (x in (0, N - 1)) and (y in (0, N - 1))
        if corner: continue
        if x in (0, N - 1) or y in (0, N - 1):
            put(x, y, OUTLINE); continue
        if x == 1 or y == 1: put(x, y, hexc('#4A515E')); continue          # light top/left edge
        if x == N - 2 or y == N - 2: put(x, y, hexc('#15181D')); continue  # dark bottom/right edge
        r = random.random()
        base = '#262B34' if r < 0.62 else '#2C323C' if r < 0.84 else '#20242C' if r < 0.96 else '#343B46'
        put(x, y, hexc(base))

# ---- the letters, 6 x 9 each with two-pixel strokes
O = [".####.", "######", "##..##", "##..##", "##..##", "##..##", "##..##", "######", ".####."]
F = ["######", "######", "##....", "##....", "#####.", "#####.", "##....", "##....", "##...."]
A = [".####.", "######", "##..##", "##..##", "######", "######", "##..##", "##..##", "##..##"]
letters = [O, F, A]
LW, LH, GAP = 6, 9, 2
text_w = LW * 3 + GAP * 2           # 22
x0 = 4                              # outline from x=3 to x=27, same span as the hotbar
y0 = 7

face = set()
for i, glyph in enumerate(letters):
    for gy, row in enumerate(glyph):
        for gx, ch in enumerate(row):
            if ch == '#': face.add((x0 + i * (LW + GAP) + gx, y0 + gy))

# 3D side: one pixel down and to the right, like the Minecraft title
side = {(x + 1, y + 1) for x, y in face} | {(x, y + 1) for x, y in face} | {(x + 1, y) for x, y in face}
side -= face
# Outline round face and side
body = face | side
outline = {(x + dx, y + dy) for x, y in body for dx in (-1, 0, 1) for dy in (-1, 0, 1)} - body

for x, y in outline: put(x, y, OUTLINE)
for x, y in side: put(x, y, hexc('#7A4E12') if (x + y) % 3 else hexc('#6A420E'))
# Gold face, light at the top and darker towards the bottom, with a few glints
rows = ['#FFF0B0', '#FFE08A', '#FFD36A', '#F7C352', '#F0B640', '#E8AA36', '#DE9D2C', '#D29026', '#C48222']
for x, y in face:
    put(x, y, hexc(rows[y - y0]))
for x, y in face:
    # bright left edge on each stroke, darker right edge
    if (x - 1, y) not in face: put(x, y, hexc('#FFF6CC') if y - y0 < 4 else hexc(rows[max(0, y - y0 - 2)]))
    elif (x + 1, y) not in face: put(x, y, hexc(rows[min(8, y - y0 + 2)]))

# ---- a hotbar of six mods underneath, one coloured gem per slot
SLOT, SLOTS = 3, 6
bar_w = SLOTS * SLOT + SLOTS + 1    # 25
bx = (N - bar_w) // 2
by = y0 + LH + 5
gems = ['#4FA3FF', '#FFB02E', '#4DE3D0', '#9B7BFF', '#E0566B', '#7BD35A']
for x in range(bx, bx + bar_w):
    for y in range(by, by + SLOT + 2):
        put(x, y, hexc('#0E1014'))
for i, g in enumerate(gems):
    sx = bx + 1 + i * (SLOT + 1)
    c = hexc(g)
    light = tuple(min(255, int(v + (255 - v) * 0.55)) for v in c[:3]) + (255,)
    dark = tuple(int(v * 0.62) for v in c[:3]) + (255,)
    for dx in range(SLOT):
        for dy in range(SLOT):
            put(sx + dx, by + 1 + dy, c)
    put(sx, by + 1, light)
    put(sx + 2, by + 3, dark)
# a lighter rim round the bar, like the hotbar's frame
for x in range(bx, bx + bar_w):
    put(x, by - 1, hexc('#3C424D'))
img = Image.new('RGBA', (N, N))
for y in range(N):
    for x in range(N):
        img.putpixel((x, y), px[y][x])
img.save(out.replace('.png', '-32.png'))
img.resize((256, 256), Image.NEAREST).save(out)

sheet = Image.new('RGBA', (600, 300), hexc('#1E1E1E'))
sheet.paste(Image.new('RGBA', (600, 150), hexc('#F2F2F2')), (0, 150))
x = 10
for size in (128, 64, 48, 32):
    small = img.resize((size, size), Image.NEAREST if size % 32 == 0 else Image.BOX)
    sheet.alpha_composite(small, (x, 10)); sheet.alpha_composite(small, (x, 160)); x += size + 20
sheet.save(out.replace('.png', '-sizes.png'))
