#!/usr/bin/env python3
"""Generates assets/ and data/ for Rework into common/src/main/resources.

Re-run after changing anything here:  python3 tools/gen_resources.py
Textures are 16x16 procedural placeholders - replace them with real art.
"""
import json
import random
import struct
import zlib
from pathlib import Path

NS = "rework"
# Same colour as FrozenTint.hue() in the client code (white blended 50% towards 150,190,255), as an RGB int.
ITEM_TINT = 0xCBDFFF
ROOT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources"
ASSETS = ROOT / "assets" / NS
DATA = ROOT / "data" / NS
MC_DATA = ROOT / "data" / "minecraft"


def write_json(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n")


# ------------------------------------------------------------------ textures
def write_png(path: Path, pixels) -> None:
    """pixels: 16 rows of 16 (r,g,b,a) tuples."""
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in pixels)

    def chunk(tag, body):
        c = struct.pack(">I", len(body)) + tag + body
        return c + struct.pack(">I", zlib.crc32(tag + body) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def noise_tex(name, base, spread, seed, alpha=255, mask=None, bricks=False):
    rng = random.Random(seed)
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            if mask and not mask(x, y, rng):
                row.append((0, 0, 0, 0))
                continue
            d = rng.randint(-spread, spread)
            r, g, b = (max(0, min(255, c + d)) for c in base)
            if bricks and (y % 8 == 0 or x % 8 == (0 if (y // 8) % 2 == 0 else 4)):
                r, g, b = (int(c * 0.78) for c in (r, g, b))
            row.append((r, g, b, alpha))
        rows.append(row)
    write_png(ASSETS / "textures" / "block" / f"{name}.png", rows)


# ------------------------------------------------------------ frozen blocks
# One entry per "frozen_<id>" block that Frost Crust creates (keep in step with FROZEN_SURFACES in ModBlocks.java).
#   kind   - "layers" (sandstone: own bottom texture); the other kinds only matter for "top" (logs/columns)
#   color  - unused now that the vanilla textures are reused; kept as a reference
#   axis   - True for blocks with an axis property (logs, deepslate): x/y/z blockstate variants
#   tool   - which tool mines it (mineable tag)
#   spin   - random 90-degree turns per block (only for patternless blocks; boards and bricks must stay level)

_WOODS = {"oak": (162, 130, 78), "spruce": (114, 84, 48), "birch": (192, 175, 121), "jungle": (160, 115, 81),
          "acacia": (168, 90, 50), "dark_oak": (66, 43, 20), "mangrove": (117, 54, 48), "cherry": (226, 178, 172),
          "pale_oak": (227, 215, 205), "crimson": (101, 48, 70), "warped": (43, 104, 99)}


def _frozen_table():
    t = {}
    for w, c in _WOODS.items():
        log = "stem" if w in ("crimson", "warped") else "log"
        dark = tuple(int(v * 0.72) for v in c)
        t[f"{w}_planks"] = dict(kind="planks", color=c, axis=False, tool="axe", spin=False)
        t[f"{w}_{log}"] = dict(kind="log", color=dark, top=c, axis=True, tool="axe", spin=False)
        t[f"stripped_{w}_{log}"] = dict(kind="log", color=c, top=c, axis=True, tool="axe", spin=False)

    def add(name, kind, color, tool="pickaxe", spin=False, **extra):
        t[name] = dict(kind=kind, color=color, axis=False, tool=tool, spin=spin, **extra)

    add("stone", "stone", (125, 125, 125), spin=True)
    add("smooth_stone", "stone", (160, 160, 160), cover=0.25)
    add("granite", "stone", (149, 103, 85), spin=True)
    add("diorite", "stone", (188, 188, 188), spin=True)
    add("andesite", "stone", (136, 136, 137), spin=True)
    add("tuff", "stone", (108, 109, 102), spin=True)
    add("calcite", "stone", (223, 224, 220), cover=0.2)
    add("cobblestone", "cobble", (127, 127, 127), spin=True)
    add("mossy_cobblestone", "cobble", (105, 125, 95), spin=True)
    add("cobbled_deepslate", "cobble", (77, 77, 81), spin=True)
    add("polished_deepslate", "stone", (72, 72, 73), cover=0.3)
    for n, c in (("stone_bricks", (122, 122, 122)), ("mossy_stone_bricks", (105, 122, 98)),
                 ("cracked_stone_bricks", (118, 118, 118)), ("chiseled_stone_bricks", (120, 120, 120)),
                 ("deepslate_bricks", (70, 70, 71))):
        add(n, "stone_bricks", c)
    add("deepslate_tiles", "bricks", (54, 54, 55), courses=4)
    add("bricks", "bricks", (150, 97, 83), courses=4)
    add("sandstone", "layers", (216, 203, 155), top=(216, 203, 155))
    t["deepslate"] = dict(kind="column_stone", color=(80, 80, 82), top=(80, 80, 82), axis=True, tool="pickaxe", spin=False)
    t["blackstone"] = dict(kind="column_stone", color=(42, 36, 41), top=(50, 45, 50), axis=False, tool="pickaxe", spin=False)
    return t


FROZEN = _frozen_table()


def _title(name):
    return " ".join(w.capitalize() for w in name.split("_"))


def _vanilla_textures(name, spec):
    """Vanilla block textures the frozen model reuses (tinted at runtime, see FrozenTint): side, end, bottom."""
    if spec["kind"] == "layers":                      # sandstone
        return {"side": name, "end": f"{name}_top", "bottom": f"{name}_bottom"}
    if "top" in spec:                                 # logs, stems, deepslate, blackstone
        return {"side": name, "end": f"{name}_top", "bottom": f"{name}_top"}
    return {"side": name, "end": name, "bottom": name}


def make_frozen_shine():
    """Sparse glass-like glints (opaque pixels on transparent), drawn over every face of a frozen block."""
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for (x, y, c) in ((1, 5, (214, 236, 252)), (2, 4, (240, 250, 255)), (3, 3, (240, 250, 255)),
                      (4, 2, (240, 250, 255)), (5, 1, (214, 236, 252)),
                      (1, 8, (214, 236, 252)), (2, 7, (232, 246, 255)), (3, 6, (214, 236, 252)),
                      (12, 13, (214, 236, 252)), (13, 12, (240, 250, 255)), (14, 11, (214, 236, 252))):
        px[y][x] = (*c, 255)
    write_png(ASSETS / "textures" / "block" / "frozen_shine.png", px)


def make_textures():
    # Hand-drawn 16x16 art lives in tools/art (made by tools/make_art.py); copy it into the assets.
    tex_dir = ASSETS / "textures" / "block"
    tex_dir.mkdir(parents=True, exist_ok=True)
    make_frozen_shine()
    art_dir = Path(__file__).resolve().parent / "art"
    for art in ("frost_vent_side_chilling", "frost_vent_side_dormant", "frost_vent_top_chilling",
                "frost_vent_top_dormant", "frost_crust", "frost_crust_2", "frost_crust_3"):
        (tex_dir / f"{art}.png").write_bytes((art_dir / f"{art}.png").read_bytes())


# -------------------------------------------------------------------- models
def block_model(name, parent, textures, extra=None):
    m = {"textures": textures}
    if parent:
        m["parent"] = parent
    if extra:
        m.update(extra)
    write_json(ASSETS / "models" / "block" / f"{name}.json", m)


def item_def(name, model):
    write_json(ASSETS / "items" / f"{name}.json",
               {"model": {"type": "minecraft:model", "model": f"{NS}:{model}"}})


def make_models_and_states():
    tex = lambda n: f"{NS}:block/{n}"

    # frost_vent: plain cube, all art is baked into our own textures (no dependency on vanilla texture names)
    for mode in ("chilling", "dormant"):
        block_model(f"frost_vent_{mode}", "minecraft:block/cube_bottom_top", {
            "top": tex(f"frost_vent_top_{mode}"),
            "bottom": tex("frost_vent_side_dormant"),
            "side": tex(f"frost_vent_side_{mode}"),
        })
    write_json(ASSETS / "blockstates" / "frost_vent.json", {"variants": {
        f"mode={m}": {"model": f"{NS}:block/frost_vent_{m}"} for m in ("chilling", "dormant")}})
    item_def("frost_vent", "block/frost_vent_chilling")

    # frost_crust: one plane on the DOWN face of the cell, rotated onto each other face.
    # Three growth stages (property "stage"), each with its own denser texture, like pink petals.
    for stage, texname in ((1, "frost_crust"), (2, "frost_crust_2"), (3, "frost_crust_3")):
        for r in (0, 90, 180, 270):  # the plane's texture is turned, so crust patches do not all look alike
            block_model(f"frost_crust_{stage}_r{r}", "minecraft:block/block",
                        {"texture": tex(texname), "particle": "#texture"}, {
                "elements": [{"from": [0, 0.1, 0], "to": [16, 0.1, 16], "shade": False,
                              "faces": {"down": {"texture": "#texture", "rotation": r},
                                        "up": {"texture": "#texture", "rotation": r}}}]})
    rot = {"down": {}, "up": {"x": 180}, "north": {"x": 270}, "south": {"x": 90},
           "west": {"x": 90, "y": 90}, "east": {"x": 90, "y": 270}}
    parts = []
    for face, r in rot.items():  # every face has its own stage property (0 = no crust there)
        for stage in (1, 2, 3):
            apply = []  # random pick of the 4 texture turns per position
            for turn in (0, 90, 180, 270):
                v = {"model": f"{NS}:block/frost_crust_{stage}_r{turn}"}
                v.update(r)
                apply.append(v)
            parts.append({"when": {face: str(stage)}, "apply": apply})
    write_json(ASSETS / "blockstates" / "frost_crust.json", {"multipart": parts})
    write_json(ASSETS / "models" / "item" / "frost_crust.json",
               {"parent": "minecraft:item/generated", "textures": {"layer0": tex("frost_crust")}})
    item_def("frost_crust", "item/frost_crust")

    # frozen_*: a plain cube with the VANILLA textures; every face has tintindex 0 so FrozenTint (client) can
    # add the bluish hue. Items get the same tint from the item definition.
    for name, spec in FROZEN.items():
        vt = _vanilla_textures(name, spec)
        faces = {d: {"texture": "#side", "cullface": d, "tintindex": 0} for d in ("north", "south", "east", "west")}
        faces["up"] = {"texture": "#end", "cullface": "up", "tintindex": 0}
        faces["down"] = {"texture": "#bottom", "cullface": "down", "tintindex": 0}
        block_model(f"frozen_{name}", "minecraft:block/block",
                    {"side": f"minecraft:block/{vt['side']}", "end": f"minecraft:block/{vt['end']}",
                     "bottom": f"minecraft:block/{vt['bottom']}", "shine": tex("frozen_shine"),
                     "particle": "#side"},
                    {"elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces},
                                  {"from": [-0.01] * 3, "to": [16.01] * 3,   # glass-like glints, not tinted
                                   "faces": {d: {"texture": "#shine", "uv": [0, 0, 16, 16]}
                                             for d in ("north", "south", "east", "west", "up", "down")}}]})
        write_json(ASSETS / "items" / f"frozen_{name}.json", {"model": {
            "type": "minecraft:model", "model": f"{NS}:block/frozen_{name}",
            "tints": [{"type": "minecraft:constant", "value": ITEM_TINT}]}})
        model = f"{NS}:block/frozen_{name}"
        if spec["axis"]:
            variants = {"axis=y": {"model": model},
                        "axis=z": {"model": model, "x": 90},
                        "axis=x": {"model": model, "x": 90, "y": 90}}
        elif spec["spin"]:
            variants = {"": [{"model": model, "y": y} for y in (0, 90, 180, 270)]}
        else:
            variants = {"": {"model": model}}
        write_json(ASSETS / "blockstates" / f"frozen_{name}.json", {"variants": variants})

    lang = {
        f"itemGroup.{NS}.main": "Deep Freeze Rework",
        f"block.{NS}.frost_vent": "Frost Vent",
        f"block.{NS}.frost_crust": "Frost Crust",
    }
    for name in FROZEN:
        lang[f"block.{NS}.frozen_{name}"] = "Frozen " + _title(name)
    write_json(ASSETS / "lang" / "en_us.json", lang)


# ---------------------------------------------------------------------- data
def loot(name, entry_extra=None, empty=False, conditions=None):
    if empty:
        body = {"type": "minecraft:block", "pools": []}
    else:
        entry = {"type": "minecraft:item", "name": f"{NS}:{name}"}
        if entry_extra:
            entry.update(entry_extra)
        pool = {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [entry]}
        pool["conditions"] = conditions or [{"condition": "minecraft:survives_explosion"}]
        body = {"type": "minecraft:block", "pools": [pool]}
    write_json(DATA / "loot_table" / "blocks" / f"{name}.json", body)


def shaped(name, pattern, key, count):
    write_json(DATA / "recipe" / f"{name}.json", {
        "type": "minecraft:crafting_shaped", "category": "building",
        "key": key, "pattern": pattern, "result": {"id": f"{NS}:{name}", "count": count}})


def make_data():
    loot("frost_vent")
    # Frost Crust drops one crust per stage on every face, with shears or Silk Touch: a stage-3 face gives 3,
    # so stage 3 below + stage 2 on a side = 5. One pool per face and stage.
    tool = {"condition": "minecraft:any_of", "terms": [
        {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}},
        {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
            {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}
    pools = []
    for face in ("down", "up", "north", "south", "west", "east"):
        for n in (1, 2, 3):
            pools.append({"rolls": 1.0, "bonus_rolls": 0.0,
                          "entries": [{"type": "minecraft:item", "name": f"{NS}:frost_crust",
                                       "functions": [{"function": "minecraft:set_count", "count": float(n)}]}],
                          "conditions": [tool, {"condition": "minecraft:survives_explosion"},
                                         {"condition": "minecraft:block_state_property", "block": f"{NS}:frost_crust",
                                          "properties": {face: str(n)}}]})
    write_json(DATA / "loot_table" / "blocks" / "frost_crust.json", {"type": "minecraft:block", "pools": pools})

    # recipes
    # tags
    tag = lambda path, values: write_json(path, {"values": values})
    tag(DATA / "tags" / "block" / "heat_sources.json", [
        "minecraft:campfire", "minecraft:soul_campfire", "minecraft:torch", "minecraft:wall_torch",
        "minecraft:magma_block", "minecraft:lava"])
    tag(DATA / "tags" / "block" / "calcite_family.json", ["minecraft:calcite"])
    tag(DATA / "tags" / "block" / "deepslate_family.json", ["minecraft:deepslate", "minecraft:cobbled_deepslate"])
    tag(DATA / "tags" / "block" / "vent_bases.json", [
        "minecraft:calcite", "minecraft:deepslate", "minecraft:cobbled_deepslate"])
    # 26.4 ships the Ice Caves biome. The tag lets other mods' ice-cave biomes opt in as well.
    write_json(DATA / "tags" / "worldgen" / "biome" / "ice_caves.json",
               {"values": ["minecraft:ice_caves"]})

    solid = [f"{NS}:frost_vent"]
    # frozen blocks drop the original block and are mined with the original's tool
    for name in FROZEN:
        write_json(DATA / "loot_table" / "blocks" / f"frozen_{name}.json", {
            "type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
                "entries": [{"type": "minecraft:item", "name": f"minecraft:{name}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    frozen_ids = lambda tool: [f"{NS}:frozen_{n}" for n, v in FROZEN.items() if v["tool"] == tool]
    tag(MC_DATA / "tags" / "block" / "mineable" / "pickaxe.json", solid + frozen_ids("pickaxe"))
    tag(MC_DATA / "tags" / "block" / "mineable" / "axe.json", frozen_ids("axe"))
    # #rework:frozen - every frozen block, for commands, datapacks and other mods
    tag(DATA / "tags" / "block" / "frozen.json",
        frozen_ids("pickaxe") + frozen_ids("axe"))

    # Frost Crust surfaces: wood and stony blocks (optional entries, so a renamed vanilla id can't break loading)
    opt = lambda ids: [{"id": i, "required": False} for i in ids]
    tag(DATA / "tags" / "block" / "crust_surfaces.json", ["#minecraft:logs", "#minecraft:planks"] + opt([
        "minecraft:stone", "minecraft:cobblestone", "minecraft:mossy_cobblestone", "minecraft:stone_bricks",
        "minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks", "minecraft:chiseled_stone_bricks",
        "minecraft:smooth_stone", "minecraft:granite", "minecraft:diorite", "minecraft:andesite",
        "minecraft:deepslate", "minecraft:cobbled_deepslate", "minecraft:polished_deepslate",
        "minecraft:deepslate_bricks", "minecraft:deepslate_tiles", "minecraft:tuff", "minecraft:calcite",
        "minecraft:blackstone", "minecraft:sandstone", "minecraft:bricks"]))

    # worldgen: hand-written, vanilla data-driven (simple_block + placement modifiers). Not generated here,
    # because 26.4 no longer lets mods register custom Feature/PlacementModifier types the old way.
    # See data/rework/worldgen/ (frost_vent_cluster = overlay of frost_vent_clearing + frost_vent_floor).


if __name__ == "__main__":
    make_textures()
    make_models_and_states()
    make_data()
    print("generated into", ROOT)
