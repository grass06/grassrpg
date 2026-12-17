#!/usr/bin/env python3
"""Generate what GrassRPG's own monsters look like.

    python tools/gen_monsters.py

Writes into resourcepack/assets/grassrpg:
  textures/entity/monster/*.png   player-model skins for bandits, brutes and the Bandit King
  items|models .../beast/*        the limbs of dire wolves and the Moss Colossus (see Skeleton.java)
  items|models .../weapon/*       the brute's club and the king's greataxe
  items|models .../hat/*          hood and horned helmet
  items/empty.json                draws nothing: the bow an invisible archer really shoots with
and dist/monsters-preview.png, the beasts put together as the plugin does, seen from two sides.

A limb's hinge is the middle of its model (8, 8, 8); 16 units are a block, and north (low z) is
forward. The hinges themselves are in Skeleton.java; LIMBS below repeats them for the preview only.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_npc_props as props  # noqa: E402
import gen_npc_skins as skins  # noqa: E402
import monster_natives as natives  # noqa: E402
import monster_soldiers as soldiers  # noqa: E402
from gen_npc_props import ASSETS, ROOT, box  # noqa: E402
from gen_npc_skins import Character, noise, shade, write_png  # noqa: E402

# ---------------------------------------------------------------- skins

LEATHER = (92, 62, 40)
LEATHER_DARK = (58, 40, 28)
CLOTHS = [(92, 34, 32), (44, 54, 46), (52, 48, 60)]


class Bandit(Character):
    def __init__(self, tone):
        super().__init__(tone, shirt=(74, 66, 56), pants=(56, 50, 44), belt=LEATHER_DARK, seed=tone + 1)
        self.cloth = CLOTHS[tone]

    def head(self, face, x, y, w, h):
        # A cloth over nose and mouth.
        if face in ("front", "left", "right") and y >= 5 or face == "back" and y in (5, 6):
            return shade(self.cloth, 0.85 if (x + y) % 5 == 0 else 1)
        return super().head(face, x, y, w, h)

    def torso(self, face, x, y, w, h):
        if face in ("front", "back"):
            if 1 <= x <= 6 and 1 <= y <= 8:
                return LEATHER if (x + y) % 4 else LEATHER_DARK  # studded jerkin
            if face == "front" and x == y - 1:
                return LEATHER_DARK
        return super().torso(face, x, y, w, h)

    def arm(self, face, x, y, w, h, side):
        if face not in ("top", "bottom") and 7 <= y <= 9:
            return LEATHER_DARK  # bracers
        return super().arm(face, x, y, w, h, side)

    def sleeve_layer(self, face, x, y, w, h, side):
        return self.cloth if side == "r" and face != "bottom" and y <= 1 else None


class Brute(Character):
    FUR = (96, 78, 60)

    def __init__(self, tone):
        super().__init__(tone, shirt=self.FUR, pants=(70, 56, 46), sleeves="none", belt=(40, 34, 30), beard=True, seed=tone + 2)

    def head(self, face, x, y, w, h):
        if face == "front" and x == 5 and 2 <= y <= 6:
            return shade(self.skin, 0.66)  # an old scar across the eye
        return super().head(face, x, y, w, h)

    def torso(self, face, x, y, w, h):
        if face == "front" and 2 <= y <= 9:
            if x in (y // 2 + 1, y // 2 + 2):
                return LEATHER_DARK  # strap
            return self.skin if 1 <= x <= 6 else self.FUR
        return super().torso(face, x, y, w, h)

    def jacket_layer(self, face, x, y, w, h):
        if face != "bottom" and (face == "top" or y <= 2 + (x * 7) % 3):
            return shade(self.FUR, 0.8 + 0.4 * noise(x, y, 5))  # furs on the shoulders
        return None

    def arm(self, face, x, y, w, h, side):
        if face not in ("top", "bottom") and y in (2, 3, 4) and (x + y) % 3 == 0:
            return shade(self.skin, 0.6)  # war paint
        if face not in ("top", "bottom") and y >= 8:
            return (70, 70, 74) if y in (8, 10) else LEATHER_DARK
        return super().arm(face, x, y, w, h, side)

    def sleeve_layer(self, face, x, y, w, h, side):
        return shade(self.FUR, 0.8 + 0.4 * noise(x, y, 9)) if face != "bottom" and y <= 1 + x % 2 else None


class BanditKing(Character):
    PLATE = (62, 62, 70)
    GOLD = (214, 168, 48)
    CAPE = (120, 20, 30)

    def __init__(self, tone=1):
        super().__init__(tone, shirt=self.PLATE, pants=(44, 40, 44), shoes=(34, 30, 32), belt=self.GOLD, beard=True, seed=3)

    def head(self, face, x, y, w, h):
        if face == "front" and (y == 4 and 4 <= x <= 7 or y == 3 and x == 7 or y == 5 and x in (5, 6)):
            return (24, 22, 22)  # eye patch
        return super().head(face, x, y, w, h)

    def torso(self, face, x, y, w, h):
        if face == "front" and y in (2, 5) and 1 <= x <= 6:
            return self.GOLD
        if face == "front" and (x, y) in ((3, 3), (4, 3), (3, 4), (4, 4)):
            return (190, 30, 40)
        if face == "back":
            return shade(self.CAPE, 0.85 if x % 3 == 0 else 1)
        return super().torso(face, x, y, w, h)

    def jacket_layer(self, face, x, y, w, h):
        if face == "back" or face != "bottom" and y <= 1:
            return shade(self.CAPE, 0.85 if x % 3 == 0 else 1)
        return None

    def arm(self, face, x, y, w, h, side):
        return (40, 34, 32) if face != "top" and y >= 9 else self.PLATE

    def sleeve_layer(self, face, x, y, w, h, side):
        if face != "bottom" and y <= 3:
            return self.GOLD if y == 3 else shade(self.PLATE, 1.25)
        return None

    def pant_layer(self, face, x, y, w, h, side):
        if face == "back" and y <= 8:
            return shade(self.CAPE, 0.85 if x % 3 == 0 else 1)
        return shade(self.PLATE, 1.1) if face == "front" and 3 <= y <= 5 else None


SKINS = {f"bandit_{t}": Bandit(t) for t in range(3)} | {f"brute_{t}": Brute(t) for t in range(3)} | {"bandit_king": BanditKing()} | natives.SKINS | soldiers.SKINS

# ---------------------------------------------------------------- models

MATERIALS = {
    "fur": (72, 74, 82), "fur_dark": (44, 45, 52), "fur_light": (120, 120, 126), "nose": (22, 20, 22), "fang": (236, 230, 214),
    "eye": (255, 60, 30), "claw": (30, 28, 28),
    "rock": (116, 118, 116), "rock_dark": (84, 86, 86), "moss": (86, 116, 52), "moss_light": (116, 146, 64), "glow": (130, 255, 170),
    "wood": (104, 74, 46), "grip": (60, 40, 28), "steel": (176, 180, 188), "steel_dark": (104, 108, 116), "brass": (206, 160, 60),
    "cloth": (56, 46, 42), "cloth_dark": (38, 32, 30), "horn": (220, 206, 176),
}


def c(x1, x2, y1, y2, z1, z2, mat, rot=None):
    """A box given by its extent on each axis."""
    return box((x1, y1, z1), (x2, y2, z2), mat, rot)


def mid(half, y1, y2, z1, z2, mat, rot=None):
    """A box centred left to right."""
    return c(8 - half, 8 + half, y1, y2, z1, z2, mat, rot)


def turn(angle, axis, *origin):
    return {"angle": angle, "axis": axis, "origin": list(origin)}


BEAST = {
    "wolf_body": [
        mid(3.4, 5, 11.4, 4, 16, "fur"),
        mid(4.2, 4.2, 12.4, -0.6, 6, "fur_dark"),           # ruff
        mid(3.6, 3.8, 5.2, 0.4, 5.4, "fur_light"),          # chest
        mid(1.2, 11.4, 12.4, 6, 15, "fur_dark"),            # hackles
        mid(0.7, 12.4, 13.6, 1, 4, "fur_dark"), mid(0.7, 12, 13.2, 6.5, 8.5, "fur_dark"),
        mid(2.8, 4.6, 5.2, 6, 14, "fur_light"),
    ],
    "wolf_head": [
        mid(3.2, 6.4, 12.4, 1.4, 8, "fur"),
        mid(3.7, 6, 10.6, 5, 8.4, "fur_dark"),
        mid(1.7, 7.4, 9.8, -3.4, 1.4, "fur_light"),         # snout
        mid(1.4, 6, 7, -2.8, 1.6, "fur_dark"),              # jaw
        mid(0.8, 9, 10.1, -3.9, -2.8, "nose"),
        c(6.5, 7, 6.6, 7.5, -3.2, -2.7, "fang"), c(9, 9.5, 6.6, 7.5, -3.2, -2.7, "fang"),
        c(5.2, 6.8, 10, 10.9, 1.1, 1.5, "eye"), c(9.2, 10.8, 10, 10.9, 1.1, 1.5, "eye"),
        mid(3.3, 11, 11.8, 0.9, 1.6, "fur_dark"),           # brow
        c(4.9, 6.7, 12.4, 15.6, 4, 5.4, "fur_dark"), c(9.3, 11.1, 12.4, 15.6, 4, 5.4, "fur_dark"),
    ],
    "wolf_tail": [
        mid(1.2, 7, 9.4, 7.4, 12, "fur", turn(-22.5, "x", 8, 8, 8)),
        mid(1.6, 6.6, 9.8, 11.6, 17, "fur_dark", turn(-22.5, "x", 8, 8, 8)),
        mid(1, 7.2, 9.2, 17, 19, "fur_light", turn(-22.5, "x", 8, 8, 8)),
    ],
    "wolf_leg": [
        mid(1.6, 4, 9.4, 6.2, 10, "fur"),
        mid(1.1, 1, 4, 6.8, 9.2, "fur_dark"),
        mid(1.4, 0.6, 1.8, 5.6, 9.4, "fur_light"),
        c(6.9, 7.5, 0.6, 1.2, 5, 5.7, "claw"), c(8.5, 9.1, 0.6, 1.2, 5, 5.7, "claw"),
    ],
    "colossus_body": [
        mid(11, 4, 18, 2, 14, "rock"),
        mid(8.6, -2, 4, 3, 13, "rock_dark"),
        mid(11.6, 16.6, 18.8, 1.4, 14.6, "moss"),
        c(-4, 4, 12, 19.4, 4, 15, "rock_dark"), c(13, 20, 13, 20.2, 3, 12, "rock"),
        mid(2.4, 8, 12.6, 1.4, 2.4, "glow"),                # heart
        mid(3.4, 7, 8, 1.2, 2.6, "rock_dark"), mid(3.4, 12.6, 13.6, 1.2, 2.6, "rock_dark"),
        c(-3.2, 3, 8, 12, 1.6, 2.4, "moss"), c(12, 18.4, 4.4, 9, 13.6, 14.6, "moss_light"),
        c(1, 5, 19.4, 22, 6, 10, "moss_light"), c(15, 17, 20.2, 24, 6, 8, "wood"), c(13.6, 18.4, 23, 26, 5, 9.4, "moss_light"),
    ],
    "colossus_head": [
        mid(4.6, 6, 14, 0, 9, "rock"),
        mid(5, 13, 15.4, -0.6, 9.6, "moss"),
        mid(3.8, 4.6, 6.6, -1, 7, "rock_dark"),             # jaw
        c(4.4, 6.6, 9.4, 11, -0.5, 0.2, "glow"), c(9.4, 11.6, 9.4, 11, -0.5, 0.2, "glow"),
        mid(5, 11, 12.6, -1, 1, "rock_dark"),
    ],
    "colossus_arm": [
        mid(4.6, 2.6, 12, 3.6, 12.4, "rock_dark"),
        mid(5, 10.8, 13, 3.2, 12.8, "moss"),
        mid(3.2, -5, 2.6, 5, 11, "rock"),
        mid(4.8, -15.4, -5, 3, 13, "rock_dark"),            # fist
        mid(4.9, -7.4, -5.8, 2.9, 13.1, "moss_light"),
    ],
    "colossus_leg": [
        mid(4.2, -2, 9, 3.8, 12.2, "rock"),
        mid(4.8, -9.6, -2, 2.8, 13, "rock_dark"),
        mid(4.9, -3.4, -2, 2.7, 13.1, "moss"),
    ],
}

# Held like a sword: the grip around y = 1, business end up.
WEAPON = {
    "club": [
        mid(0.9, -4, 11, 7.1, 8.9, "wood"), mid(1.1, -1, 4, 6.9, 9.1, "grip"),
        mid(2.2, 10, 14, 5.8, 10.2, "wood"), mid(3, 14, 23, 5, 11, "wood"),
        mid(3.2, 15.4, 16.6, 4.8, 11.2, "steel_dark"), mid(3.2, 20.4, 21.6, 4.8, 11.2, "steel_dark"),
        c(11, 13, 17.6, 19.2, 7.2, 8.8, "steel"), c(3, 5, 17.6, 19.2, 7.2, 8.8, "steel"),
        mid(0.8, 17.6, 19.2, 3, 5, "steel"), mid(0.8, 17.6, 19.2, 11, 13, "steel"), mid(0.8, 23, 25, 7.2, 8.8, "steel"),
    ],
    "greataxe": [
        mid(0.8, -6, 24, 7.2, 8.8, "wood"), mid(1, -2, 5, 7, 9, "grip"), mid(1.2, -7, -5.6, 6.8, 9.2, "brass"),
        mid(1.4, 15, 22, 6.6, 9.4, "brass"),
        c(9.4, 12, 15.4, 21.6, 7.4, 8.6, "steel_dark"), c(12, 14.6, 13.6, 23.4, 7.5, 8.5, "steel"), c(14.6, 16, 12.4, 24.6, 7.8, 8.2, "steel"),
        c(4, 6.6, 15.4, 21.6, 7.4, 8.6, "steel_dark"), c(1.4, 4, 13.6, 23.4, 7.5, 8.5, "steel"), c(0, 1.4, 12.4, 24.6, 7.8, 8.2, "steel"),
        mid(0.7, 24, 28, 7.5, 8.5, "steel"),
    ],
}

# Worn on a head that spans 1.6..14.4; see gen_npc_props.py.
HAT = {
    "hood": [
        mid(7.4, 14.6, 16.4, 0.2, 15.6, "cloth"), mid(7.4, 1, 14.6, 14.5, 15.8, "cloth"),
        c(0.2, 1.4, 1, 14.6, 1.4, 14.5, "cloth"), c(14.6, 15.8, 1, 14.6, 1.4, 14.5, "cloth"),
        mid(7.4, 12.4, 14.6, 0, 1.4, "cloth_dark"), mid(5, 15.6, 17.2, 6, 17, "cloth_dark"),
        mid(7.9, -0.6, 2, 8, 16.4, "cloth_dark"),
    ],
    "horned_helm": [
        mid(7.2, 10.4, 16.4, 0.8, 15.2, "steel_dark"), mid(5.4, 16.4, 17.8, 2.6, 13.4, "steel_dark"),
        mid(7.5, 9.6, 11.2, 0.5, 15.5, "brass"), mid(1, 5, 10.6, 0, 1.2, "brass"), mid(0.8, 11, 18.6, 0.4, 15.6, "brass"),
        c(-3, 1, 12, 15, 6.4, 9.6, "horn"), c(-5.4, -3, 13, 18, 6.8, 9.2, "horn"), c(-6, -4.2, 18, 22, 7.2, 8.8, "horn"),
        c(15, 19, 12, 15, 6.4, 9.6, "horn"), c(19, 21.4, 13, 18, 6.8, 9.2, "horn"), c(20.2, 22, 18, 22, 7.2, 8.8, "horn"),
    ],
}

MATERIALS |= natives.MATERIALS
_beasts, _weapons, _hats = natives.build(c, mid, turn, BEAST)
BEAST |= _beasts
WEAPON |= _weapons
HAT |= _hats
GLOWING = {"eye"} | {m for m in MATERIALS if m.startswith("glow")}


def texture(name, base):
    px = [[None] * 16 for _ in range(16)]
    seed = sum(map(ord, name))
    for y in range(16):
        for x in range(16):
            k = 0.86 + 0.26 * noise(x, y, seed)
            if name.startswith("fur") or "fur" in name or name.startswith(("hyena", "panther", "yeti")):
                k = 0.82 + 0.34 * noise(x, y // 3, seed)  # strands
            elif name.startswith(("rock", "moss", "troll", "magma")):
                k = 0.78 + 0.22 * noise(x // 3, y // 3, seed) + 0.16 * noise(x, y, seed)
            elif name == "wood":
                k = 0.82 + 0.3 * noise(x, y // 6, seed)
            elif name in GLOWING:
                k = 1
            px[y][x] = shade(base, k)
    return px


def write_model(folder, name, elements, display):
    out = props.model_json(elements)
    out["textures"] = {k: v.replace("item/hat/", "item/monster/") for k, v in out["textures"].items()}
    out["display"] = display or out["display"]
    for el, e in zip(out["elements"], elements):
        if e["mat"] in GLOWING:
            el["light_emission"] = 15
    for path, data in ((("models", "item", folder), out),
                       (("items", folder), {"model": {"type": "minecraft:model", "model": f"grassrpg:item/{folder}/{name}"}})):
        target = os.path.join(ASSETS, *path, f"{name}.json")
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, indent=2)


# ---------------------------------------------------------------- preview

LIMBS = {
    "wolf": [("wolf_body", 0, 0.62, 0), ("wolf_head", 0, 0.74, 0.42), ("wolf_tail", 0, 0.74, -0.46), ("wolf_leg", 0.15, 0.46, 0.32),
             ("wolf_leg", -0.15, 0.46, 0.32), ("wolf_leg", 0.15, 0.46, -0.34), ("wolf_leg", -0.15, 0.46, -0.34)],
    "colossus": [("colossus_body", 0, 1.65, 0), ("colossus_head", 0, 2.25, 0.25), ("colossus_arm", 0.85, 2.1, 0),
                 ("colossus_arm", -0.85, 2.1, 0), ("colossus_leg", 0.36, 1.1, 0), ("colossus_leg", -0.36, 1.1, 0)],
}


def render(parts, size, scale, yaw, centre):
    """Draws [(elements, x, y, z)] from slightly above; +z, the beast's front, is turned by yaw."""
    img = [[(40, 44, 52, 255)] * size for _ in range(size)]
    depth = [[-1e9] * size for _ in range(size)]
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(0.35), math.sin(0.35)
    step = 0.45 / scale * 16
    for elements, ox, oy, oz in parts:
        for e in elements:
            f, t, base = e["from"], e["to"], MATERIALS.get(e["mat"]) or props.MATERIALS[e["mat"]]
            for axis in range(3):
                for side, k in ((f[axis], (0.8, 0.62, 0.9)[axis]), (t[axis], (0.8, 1.1, 0.72)[axis])):
                    u, v = [a for a in range(3) if a != axis]
                    for i in range(int((t[u] - f[u]) / step) + 1):
                        for j in range(int((t[v] - f[v]) / step) + 1):
                            p = [0, 0, 0]
                            p[axis], p[u], p[v] = side, min(t[u], f[u] + i * step), min(t[v], f[v] + j * step)
                            if e.get("rot"):
                                r = e["rot"]
                                a, o = math.radians(r["angle"]), r["origin"]
                                m, n = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[r["axis"]]
                                dm, dn = p[m] - o[m], p[n] - o[n]
                                p[m], p[n] = o[m] + dm * math.cos(a) - dn * math.sin(a), o[n] + dm * math.sin(a) + dn * math.cos(a)
                            # The game turns item displays half way round, so north points along +z.
                            x, y, z = ox - (p[0] - 8) / 16, oy + (p[1] - 8) / 16 - centre, oz - (p[2] - 8) / 16
                            rx, rz = x * cy + z * sy, -x * sy + z * cy
                            px, py, d = int(size / 2 + rx * scale), int(size / 2 - (y * cp - rz * sp) * scale), rz * cp + y * sp
                            if 0 <= px < size and 0 <= py < size and d > depth[py][px]:
                                depth[py][px] = d
                                lit = 1 if e["mat"] in GLOWING else k * (0.9 + 0.2 * noise(int(p[u] * 1.0), int(p[v] * 1.0), axis))
                                img[py][px] = shade(base + (255,), lit)
    return img


def main():
    for name, who in SKINS.items():
        write_png(os.path.join(ASSETS, "textures", "entity", "monster", f"{name}.png"), 64, 64, skins.paint(who))
    for name, colour in MATERIALS.items():
        write_png(os.path.join(ASSETS, "textures", "item", "monster", f"{name}.png"), 16, 16, texture(name, colour))
    for name, e in BEAST.items():
        write_model("beast", name, e, {"fixed": {"scale": [1, 1, 1]}})
    held = {"rotation": [0, -90, 10], "translation": [0, 5, 0.5], "scale": [1, 1, 1]}
    for name, e in WEAPON.items():
        write_model("weapon", name, e, {"thirdperson_righthand": held, "thirdperson_lefthand": held,
                                        "gui": {"rotation": [0, 0, -45], "translation": [0, -2, 0], "scale": [0.6, 0.6, 0.6]}})
    for name, e in HAT.items():
        write_model("hat", name, e, None)
    with open(os.path.join(ASSETS, "items", "empty.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"model": {"type": "minecraft:empty"}}, f, indent=2)

    size = 260
    views = []
    for beast, prefix, scale, centre in (("wolf", "wolf", 150, 0.6), ("wolf", "hyena", 150, 0.6), ("wolf", "icewolf", 150, 0.6), ("wolf", "panther", 150, 0.6),
                                         ("colossus", "colossus", 75, 1.5), ("colossus", "yeti", 75, 1.5), ("colossus", "troll", 75, 1.5),
                                         ("colossus", "magma", 75, 1.5)):
        parts = [(BEAST[m.replace(beast, prefix, 1)], x, y, z) for m, x, y, z in LIMBS[beast]]
        views.append(render(parts, size, scale, 0.6, centre))
    flip = [dict(e, **{"from": [16 - e["to"][0], *e["from"][1:]], "to": [16 - e["from"][0], *e["to"][1:]]}) for e in BEAST["scorpion_leg"]]
    parts = [(BEAST[m], x, y, z) for m, x, y, z in natives.SCORPION_LIMBS]
    parts += [(BEAST["scorpion_leg"], 0.3, 0.4, z) for z in (0.25, 0, -0.25)] + [(flip, -0.3, 0.4, z) for z in (0.25, 0, -0.25)]
    views += [render(parts, size, 130, a, 0.6) for a in (0.6, -1.3)]
    views += [render([(WEAPON[w], 0, 0, 0)], size, 100, 0.5, 0.3) for w in WEAPON]
    views += [render([(HAT[h], 0, 0, 0)], size, 100, 0.5, 0.3) for h in HAT]
    for who in SKINS:
        if who.endswith(("_1", "_2")) and not who.startswith("elf"):
            continue
        tile = [[(40, 44, 52, 255)] * size for _ in range(size)]
        for n, over in enumerate((False, True)):
            flat = skins.front_view(skins.paint(SKINS[who]), over)
            for y in range(size):
                for x in range(130):
                    u, v = (x - 8) // 7, y // 7
                    if 0 <= u < 16 and v < 32 and flat[v][u]:
                        tile[y][x + 130 * n] = flat[v][u]
        views.append(tile)
    blank = [[(40, 44, 52, 255)] * size for _ in range(size)]
    views += [blank] * (-len(views) % 8)
    rows = [views[i:i + 8] for i in range(0, len(views), 8)]
    sheet = [sum((v[y] for v in row), []) for row in rows for y in range(size)]
    write_png(os.path.join(ROOT, "dist", "monsters-preview.png"), size * 8, size * len(rows), sheet)
    print(f"Wrote {len(SKINS)} skins, {len(BEAST)} limbs, {len(WEAPON)} weapons and {len(HAT)} hats")


if __name__ == "__main__":
    main()
