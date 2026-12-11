#!/usr/bin/env python3
"""Builds the denser Frost Crust textures (stage 2 and 3) from tools/art/frost_crust.png (stage 1).

    python3 tools/make_crust_stages.py     (needs Pillow)

Each stage keeps everything from the one before and adds more crystals, so stacking crust looks like growth.
"""
import random
from pathlib import Path

from PIL import Image

ART = Path(__file__).resolve().parent / "art"
WHITE, LIGHT, MID = (234, 249, 255, 255), (207, 239, 255, 255), (127, 199, 232, 255)


def grow(src, seed, clusters, film):
    rng = random.Random(seed)
    img = src.copy()

    def put(x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            img.putpixel((x, y), c)

    def free(x, y):
        return 0 <= x < 16 and 0 <= y < 16 and img.getpixel((x, y))[3] == 0

    placed = 0
    for _ in range(400):
        if placed >= clusters:
            break
        x, y = rng.randrange(1, 15), rng.randrange(1, 15)
        spots = [(x, y), (x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
        if not all(free(*s) for s in spots):
            continue
        put(x, y, WHITE)
        for sx, sy in spots[1:]:
            put(sx, sy, LIGHT if rng.random() < 0.6 else MID)
        placed += 1
    # thin frosty film over what is left
    for y in range(16):
        for x in range(16):
            if free(x, y) and rng.random() < film:
                put(x, y, LIGHT if rng.random() < 0.7 else MID)
    return img


if __name__ == "__main__":
    s1 = Image.open(ART / "frost_crust.png").convert("RGBA")
    s2 = grow(s1, 21, clusters=7, film=0.0)
    s3 = grow(s2, 22, clusters=6, film=0.45)
    s2.save(ART / "frost_crust_2.png")
    s3.save(ART / "frost_crust_3.png")
    print("wrote frost_crust_2.png, frost_crust_3.png")
