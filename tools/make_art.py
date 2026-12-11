#!/usr/bin/env python3
"""Draws the 16x16 block textures into tools/art/ (hand-tuned procedural pixel art, fixed seeds).

    python3 tools/make_art.py          (needs Pillow: pip install pillow)

gen_resources.py copies tools/art/*.png into the mod's assets, so run this first if you change the art.
"""
import math
import random
from pathlib import Path

from PIL import Image

SIDE_SEED, TOP_SEED = 3, 5
OUT = Path(__file__).resolve().parent / "art"
N = 16

# ---- palettes -------------------------------------------------------------
STONE = [(30, 30, 34), (48, 48, 53), (68, 68, 73), (92, 92, 97), (116, 116, 121)]  # deepslate greys
ICE = {
    "white": (238, 252, 254),
    "light": (205, 241, 249),
    "mid": (160, 220, 234),
    "deep": (108, 178, 200),
    "dark": (66, 128, 150),
}
HOLE = [(10, 12, 20), (18, 20, 32), (28, 31, 44)]


def clamp(v):
    return max(0, min(255, int(v)))


def shade(c, f):
    return tuple(clamp(v * f) for v in c)


def px_image(fn):
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for y in range(N):
        for x in range(N):
            img.putpixel((x, y), fn(x, y))
    return img


# ---- stone ----------------------------------------------------------------
def deepslate_grid(seed):
    """Deepslate: dark horizontal strata with short light/dark dashes and the odd crack. Tileable."""
    rng = random.Random(seed)
    # one base tone per row, drifting so neighbouring rows differ like layered rock
    row_tone = []
    t = 2
    for y in range(N):
        t = max(1, min(3, t + rng.choice([-1, 0, 0, 1])))
        row_tone.append(t)
    grid = {(x, y): row_tone[y] for x in range(N) for y in range(N)}
    # short horizontal dashes (lighter or darker), 2-5 px long
    for _ in range(26):
        y = rng.randrange(N)
        x0 = rng.randrange(N)
        ln = rng.randint(2, 5)
        delta = rng.choice([-1, 1, 1])
        for dx in range(ln):
            x = (x0 + dx) % N
            grid[(x, y)] = max(0, min(4, row_tone[y] + delta))
    # speckle
    for _ in range(18):
        x, y = rng.randrange(N), rng.randrange(N)
        grid[(x, y)] = max(0, min(4, grid[(x, y)] + rng.choice([-1, 1])))
    return {k: STONE[v] for k, v in grid.items()}


def stone_side():
    g = deepslate_grid(7)
    img = px_image(lambda x, y: g[(x, y)] + (255,))
    for x in range(N):  # darker bottom edge
        img.putpixel((x, 15), STONE[0] + (255,))
    return img


def ice_fringe():
    """Overlay for minecraft:block/deepslate: ice cap and icicles on top, rest transparent."""
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    rng = random.Random(5)
    lengths = [3, 5, 2, 6, 3, 4, 7, 3, 2, 5, 3, 6, 4, 2, 5, 3]
    for x in range(N):
        L = lengths[x] + rng.choice([0, 0, 1])
        for y in range(L + 1):
            if y <= 1:
                col = ICE["white"] if y == 0 else ICE["light"]
            elif y == L:
                col = ICE["deep"]
            else:
                col = ICE["light"] if (x + y) % 3 else ICE["mid"]
            img.putpixel((x, y), col + (255,))
        if L + 2 < N:
            img.putpixel((x, L + 1 + (0 if L > 1 else 1)), img.getpixel((x, L + 1 + (0 if L > 1 else 1))))
        sy = L + 1
        if sy < N and img.getpixel((x, sy))[3] == 0:
            img.putpixel((x, sy), (0, 0, 0, 70))  # shadow under the tip
    return img


# ---- vent tops ------------------------------------------------------------
def hole_mask(seed, radius, jag):
    rng = random.Random(seed)
    cx, cy = 7.5, 7.5
    phase = [rng.uniform(0, 2 * math.pi) for _ in range(3)]
    def inside(x, y, grow=0.0):
        dx, dy = x - cx, y - cy
        ang = math.atan2(dy, dx)
        r = radius + grow + jag * (math.sin(3 * ang + phase[0]) + 0.6 * math.sin(5 * ang + phase[1]))
        return math.hypot(dx, dy) <= r
    return inside


def vent_top_dormant():
    """Overlay for minecraft:block/deepslate_top: just the vent hole and a worn lip, rest transparent."""
    inside = hole_mask(3, 4.6, 0.55)
    def f(x, y):
        if inside(x, y):
            d = math.hypot(x - 7.5, y - 7.5)
            return HOLE[0 if d < 3.2 else 1] + (255,)
        if inside(x, y, 1.3):
            return (0, 0, 0, 90)  # soft shadow lip
        return (0, 0, 0, 0)
    return px_image(f)


def vent_top_chilling():
    rng = random.Random(33)
    inside = hole_mask(8, 4.4, 0.9)
    rim_in = hole_mask(8, 4.4, 0.9)
    def f(x, y):
        if inside(x, y):
            d = math.hypot(x - 7.5, y - 7.5)
            return HOLE[0 if d < 3.4 else 1] + (255,)
        if rim_in(x, y, 1.2):
            return ICE["dark"] + (255,)
        if rim_in(x, y, 2.2):
            return ICE["deep"] + (255,)
        # frosted surface: mostly pale with speckles
        pick = rng.random()
        col = ICE["white"] if pick < 0.45 else ICE["light"] if pick < 0.85 else ICE["mid"]
        return col + (255,)
    img = px_image(f)
    # a few spikes of ice poking into the hole
    for (x, y) in [(5, 5), (10, 5), (5, 10), (10, 10), (7, 3), (8, 12)]:
        r, g, b, a = img.getpixel((x, y))
        if (r, g, b) in HOLE:
            img.putpixel((x, y), ICE["deep"] + (255,))
    return img


# ---- crust (overlay, transparent gaps) -----------------------------------
CRUST_GRID = """
. . . . . . . . . . . . . . . .
. . . . . . . . . . . . . . . .
. . . . . . . . . . . w . . . .
. . . . . . . . . . w l b w . .
. w . . . w . . . . . l l . . .
w l b w . l l . . . . . w . . .
. l l . . w . . w . . . . . . .
. . w . . . . w l b w . . . . .
. . . . . . . l l . . . . . . .
. . . . . . . . w . . . . . . .
. . w . . . . . . . . . . . . .
. w l b w . . . . . . . w . . .
. . l l . . . . . . . w l b w .
. . . w . . . . . . . l l . . .
. . . . . . . . . . . . w . . .
. . . . . . . . . . . . . . . .
"""
CRUST_COLORS = {
    ".": (0, 0, 0, 0),
    "w": (234, 249, 255, 255),   # near-white crystal tip
    "l": (207, 239, 255, 255),   # light ice
    "b": (127, 199, 232, 255),   # blue ice
}


def frost_crust():
    """Pixel-exact from CRUST_GRID (transparent gaps, so it works as a wall/floor overlay)."""
    rows = [r.split() for r in CRUST_GRID.strip().splitlines()]
    assert len(rows) == N and all(len(r) == N for r in rows), "crust grid must be 16x16"
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            img.putpixel((x, y), CRUST_COLORS[ch])
    return img


def deepslate_base(seed, mean):
    """Own deepslate-style tile (no Mojang pixels): chunky angular patches, dark seams, bright L-shaped chips. Tileable."""
    rng = random.Random(seed)
    g = [[mean] * N for _ in range(N)]
    def paint(tone, steps, horizontal_bias=0.65):
        x, y = rng.randrange(N), rng.randrange(N)
        for _ in range(steps):
            g[y % N][x % N] = max(0, min(4, tone))
            if rng.random() < horizontal_bias:
                x += rng.choice([-1, 1])
            else:
                y += rng.choice([-1, 1])
    for _ in range(10):                       # big mid/light patches
        paint(mean + 1, rng.randint(10, 18))
    for _ in range(9):                        # dark pockets
        paint(0, rng.randint(6, 12), 0.5)
    for _ in range(8):                        # darker-than-base seams
        paint(max(0, mean - 1), rng.randint(8, 14), 0.8)
    for _ in range(6):                        # bright chips
        paint(min(4, mean + 2), rng.randint(3, 6), 0.5)
    return px_image(lambda x, y: STONE[g[y][x]] + (255,))


def over(base, overlay):
    out = base.copy()
    out.alpha_composite(overlay)
    return out


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    side = deepslate_base(SIDE_SEED, 2)
    top = deepslate_base(TOP_SEED, 3)
    art = {
        "frost_vent_side_dormant": side,
        "frost_vent_side_chilling": over(side, ice_fringe()),
        "frost_vent_top_dormant": over(top, vent_top_dormant()),
        "frost_vent_top_chilling": vent_top_chilling(),
        "frost_crust": frost_crust(),
    }
    # your own hand-supplied textures in tools/art_custom/ always win over the generated ones
    custom = OUT.parent / "art_custom"
    for name in list(art):
        f = custom / f"{name}.png"
        if f.exists():
            art[name] = Image.open(f).convert("RGBA")
    for name, img in art.items():
        img.save(OUT / f"{name}.png")
    # preview sheet (x12) for a quick look; not used by the game
    sheet = Image.new("RGBA", (3 * 16 * 12 + 4 * 12, 2 * 16 * 12 + 3 * 12), (20, 21, 28, 255))
    for i, (name, img) in enumerate(art.items()):
        tile = Image.new("RGBA", (N, N), (70, 70, 75, 255))
        tile.alpha_composite(img)
        big = tile.resize((16 * 12, 16 * 12), Image.NEAREST)
        sheet.paste(big, (12 + (i % 3) * (16 * 12 + 12), 12 + (i // 3) * (16 * 12 + 12)))
    sheet.save(OUT / "_preview.png")
    print("wrote", ", ".join(art))


if __name__ == "__main__":
    main()
