"""Procedural 16x16 'frosted' textures for the frozen_* blocks: the block's own pattern (boards, bricks, bark...)
in desaturated grey-blue, covered in patches of ice. Everything is seeded, so output is stable.

Used by gen_resources.py. Each maker returns 16 rows of 16 (r, g, b, 255) tuples.
"""
import random

N = 16
ICE_SHADES = [(0.80, (240, 252, 255)), (0.55, (214, 240, 252)), (0.30, (190, 226, 246)), (0.12, (160, 208, 236))]
FROST_TINT = (112, 122, 138)


def _clamp(v):
    return max(0, min(255, int(v)))


def _mul(c, f):
    return tuple(_clamp(v * f) for v in c)


def _mix(a, b, t):
    return tuple(_clamp(a[i] * (1 - t) + b[i] * t) for i in range(3))


def frost(color, amount=0.55):
    """Pulls a vanilla-ish colour towards cold grey-blue, keeping a hint of the original."""
    return _mix(color, FROST_TINT, amount)


def _grid(fn):
    return [[fn(x, y) for x in range(N)] for y in range(N)]


def _blobs(rng, count, rmin, rmax):
    """Wrapping ice-coverage map: 0 = bare, up to 1 = thick ice at a blob's centre."""
    lvl = [[0.0] * N for _ in range(N)]
    for _ in range(count):
        cx, cy, r = rng.uniform(0, N), rng.uniform(0, N), rng.uniform(rmin, rmax)
        sx = rng.uniform(0.7, 1.4)
        for y in range(N):
            for x in range(N):
                dx = min(abs(x - cx), N - abs(x - cx)) * sx
                dy = min(abs(y - cy), N - abs(y - cy))
                d = (dx * dx + dy * dy) ** 0.5
                if d < r:
                    lvl[y][x] = max(lvl[y][x], 1 - d / r + rng.uniform(-0.08, 0.08))
    return lvl


def _ice_color(level, rng):
    for threshold, color in ICE_SHADES:
        if level > threshold:
            return _mul(color, 1 + rng.uniform(-0.02, 0.02))
    return None


def _noise_base(base, rng, spread=0.16):
    return _grid(lambda x, y: _mul(base, 1 + rng.choice((-1, -0.5, 0, 0.5, 1)) * spread))


def _apply_ice(px, lvl, rng, only=None):
    for y in range(N):
        for x in range(N):
            if only and not only(x, y):
                continue
            c = _ice_color(lvl[y][x], rng)
            if c:
                px[y][x] = c
    return px


def _rgba(px):
    return [[(*c, 255) for c in row] for row in px]


# --------------------------------------------------------------------------- makers
def stone(color, seed, cover=0.45):
    rng = random.Random(seed)
    base = frost(color)
    px = _noise_base(base, rng)
    px = _apply_ice(px, _blobs(rng, int(2 + cover * 8), 2.5, 5.5), rng)
    return _rgba(px)


def cobble(color, seed, cover=0.4):
    rng = random.Random(seed)
    base = frost(color)
    seeds = [(rng.uniform(0, N), rng.uniform(0, N)) for _ in range(7)]
    tone = [rng.uniform(0.82, 1.12) for _ in seeds]

    def cell(x, y):
        best, second, bi = 1e9, 1e9, 0
        for i, (sx, sy) in enumerate(seeds):
            dx, dy = min(abs(x - sx), N - abs(x - sx)), min(abs(y - sy), N - abs(y - sy))
            d = (dx * dx + dy * dy) ** 0.5
            if d < best:
                best, second, bi = d, best, i
            elif d < second:
                second = d
        return bi, second - best

    def pix(x, y):
        i, edge = cell(x, y)
        c = _mul(base, tone[i] * (1 + rng.choice((-1, 0, 1)) * 0.06))
        return _mul(c, 0.62) if edge < 1.1 else c

    px = _grid(pix)
    px = _apply_ice(px, _blobs(rng, int(2 + cover * 8), 2.5, 5.0), rng)
    return _rgba(px)


def planks(color, seed):
    rng = random.Random(seed)
    base = frost(color, 0.5)
    joint = [rng.randrange(2, 14) for _ in range(4)]
    grain = [[rng.uniform(0.9, 1.1) for _ in range(N)] for _ in range(4)]

    def pix(x, y):
        board, row = divmod(y, 4)
        if row == 3:
            return _mul(base, 0.6)
        if x == joint[board]:
            return _mul(base, 0.68)
        return _mul(base, grain[board][(x + row * 3) % N] * (1 + rng.choice((-1, 0, 1)) * 0.05))

    px = _grid(pix)
    px = _apply_ice(px, _blobs(rng, 5, 1.6, 3.2), rng)
    return _rgba(px)


def log_side(color, seed, stripped=False):
    """Bark: dark grooves, ridged plates of uneven length and per-pixel grain, tinted blue, with small ice
    patches frosting the ridges."""
    rng = random.Random(seed)
    base = _mix(color, (96, 118, 150), 0.42)          # clearly bluish, still wood-coloured underneath
    contrast = 0.5 if stripped else 1.0
    # grooves: jagged dark vertical lines (plain on stripped logs, which are smoother)
    grooves = set()
    for gx in range(1, 16, rng.choice((3, 4))):
        x = gx
        for y in range(N):
            if rng.random() < 0.25:
                x = max(0, min(N - 1, x + rng.choice((-1, 1))))
            if not stripped or rng.random() < 0.5:
                grooves.add((x, y))
    # bark plates: each column is cut into segments with their own tone
    seg_tone = [[1.0] * N for _ in range(N)]
    for x in range(N):
        y = rng.randrange(0, 4)
        tone = rng.uniform(0.85, 1.1)
        while y < N + 4:
            length = rng.randint(3, 7)
            for dy in range(length):
                seg_tone[(y + dy) % N][x] = tone
            y += length
            tone = max(0.75, min(1.2, tone + rng.uniform(-0.18, 0.18)))

    def pix(x, y):
        t = 1 + (seg_tone[y][x] - 1) * contrast
        c = _mul(base, t * (1 + rng.choice((-1, -0.5, 0, 0.5, 1)) * 0.07 * contrast))
        if (x, y) in grooves:
            return _mul(base, 0.52 + rng.uniform(0, 0.08))
        if (x - 1, y) in grooves:
            return _mul(c, 1.12)                       # lit ridge beside a groove
        return c

    px = _grid(pix)
    # ice: small patches on the ridges plus a few short strands down the grooves
    for _ in range(5):
        cx, cy = rng.randrange(N), rng.randrange(N)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            if rng.random() < 0.65:
                shade = rng.choice(((190, 226, 246), (190, 226, 246), (160, 208, 236), (214, 240, 252)))
                px[(cy + dy) % N][(cx + dx) % N] = _mul(shade, 1 + rng.uniform(-0.03, 0.03))
    for (gx, gy) in rng.sample(sorted(grooves), min(3, len(grooves))):
        for dy in range(rng.randint(2, 3)):
            px[(gy + dy) % N][gx] = (190, 226, 246) if dy else (214, 240, 252)
    return _rgba(px)


def log_top(color, seed):
    rng = random.Random(seed)
    base = frost(color, 0.45)
    tones = [0.7, 0.7, 1.15, 0.85, 1.05, 0.8, 1.1, 0.9]

    def pix(x, y):
        ring = min(x, y, N - 1 - x, N - 1 - y)
        return _mul(base, tones[ring] * (1 + rng.choice((-1, 0, 1)) * 0.04))

    px = _grid(pix)
    for y in range(6, 10):  # thick ice in the middle
        for x in range(6, 10):
            px[y][x] = (240, 252, 255) if 7 <= x <= 8 and 7 <= y <= 8 else (190, 226, 246)
    for cx, cy in ((0, 0), (15, 0), (0, 15), (15, 15)):  # frost in the corners
        for dx in range(2):
            for dy in range(2):
                px[abs(cy - dy)][abs(cx - dx)] = (190, 226, 246)
    return _rgba(px)


def bricks(color, seed, courses=4):
    """Red-brick style: offset courses, light icy mortar."""
    rng = random.Random(seed)
    base = frost(color, 0.55)
    mortar = (176, 204, 226)
    h = N // courses

    def pix(x, y):
        course, row = divmod(y, h)
        offset = 4 if course % 2 else 0
        if row == h - 1:
            return _mul(mortar, 1 + rng.uniform(-0.06, 0.04))
        if (x + offset) % 8 == 7:
            return _mul(mortar, 1 + rng.uniform(-0.06, 0.04))
        return _mul(base, 1 + rng.choice((-1, 0, 1)) * 0.08)

    px = _grid(pix)
    px = _apply_ice(px, _blobs(rng, 3, 1.5, 2.8), rng)
    return _rgba(px)


def stone_bricks(color, seed):
    """Two courses of bevelled bricks with icy mortar."""
    rng = random.Random(seed)
    base = frost(color, 0.6)
    mortar = (170, 200, 226)

    def pix(x, y):
        course, row = divmod(y, 8)
        offset = 4 if course else 0
        col = (x + offset) % 16
        if row == 7 or col == 7 or col == 15:
            return _mul(mortar, 1 + rng.uniform(-0.05, 0.05))
        c = _mul(base, 1 + rng.choice((-1, 0, 1)) * 0.07)
        if row == 0:
            c = _mul(c, 1.18)  # lit top edge
        return c

    px = _grid(pix)
    px = _apply_ice(px, _blobs(rng, 3, 1.5, 3.0), rng, only=lambda x, y: (y % 8) in (0, 6, 7))
    return _rgba(px)


def layers(color, seed):
    """Sandstone: horizontal strata with ice flecks."""
    rng = random.Random(seed)
    base = frost(color, 0.5)
    rows = [rng.uniform(0.85, 1.12) for _ in range(N)]
    px = _grid(lambda x, y: _mul(base, rows[y] * (1 + rng.choice((-1, 0, 1)) * 0.05)))
    px = _apply_ice(px, _blobs(rng, 4, 1.8, 3.5), rng)
    return _rgba(px)
