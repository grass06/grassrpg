#!/usr/bin/env python3
"""Generate GrassRPG's NPC skins: 64x64 player-model textures, one per outfit and skin tone.

Writes resourcepack/assets/grassrpg/textures/entity/npc/<outfit>_<tone>.png (the set NpcLook.java
asks for) and a front-view preview sheet to dist/npc-skins-preview.png. No image library needed.

    python tools/gen_npc_skins.py

Each character is described by a few traits (hair, clothes, hat, apron...). The painter maps every
pixel of every box of the player model (head, body, arms, legs, plus their outer layers) back to
"which part, which face, which row/column", asks the character what colour goes there, and adds
light shading so the model reads as 3D.
"""
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "resourcepack", "assets", "grassrpg", "textures", "entity", "npc")

# ---------------------------------------------------------------- PNG

def write_png(path, w, h, px):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(px[y][x] if px[y][x] else (0, 0, 0, 0))
    def chunk(tag, data):
        c = tag + data
        return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c) & 0xFFFFFFFF)
    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)

# ---------------------------------------------------------------- model layout

def boxes(slim):
    aw = 3 if slim else 4
    # name: (u, v, w, h, d, overlay?)
    return {
        "head": (0, 0, 8, 8, 8, False), "hat": (32, 0, 8, 8, 8, True),
        "body": (16, 16, 8, 12, 4, False), "jacket": (16, 32, 8, 12, 4, True),
        "rarm": (40, 16, aw, 12, 4, False), "rsleeve": (40, 32, aw, 12, 4, True),
        "larm": (32, 48, aw, 12, 4, False), "lsleeve": (48, 48, aw, 12, 4, True),
        "rleg": (0, 16, 4, 12, 4, False), "rpant": (0, 32, 4, 12, 4, True),
        "lleg": (16, 48, 4, 12, 4, False), "lpant": (0, 48, 4, 12, 4, True),
    }

def faces(u, v, w, h, d):
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }

BASE_OF = {"hat": "head", "jacket": "body", "rsleeve": "rarm", "lsleeve": "larm",
           "rpant": "rleg", "lpant": "lleg"}
LIGHT = {"top": 1.10, "front": 1.0, "right": 0.90, "left": 0.90, "back": 0.84, "bottom": 0.72}

def shade(c, k):
    if c is None:
        return None
    a = c[3] if len(c) > 3 else 255
    return tuple(max(0, min(255, int(ch * k))) for ch in c[:3]) + (a,)

def noise(x, y, seed):
    n = (x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)
    n = (n ^ (n >> 13)) * 1274126177
    return ((n >> 8) & 0xFF) / 255.0

# ---------------------------------------------------------------- palette

SKIN = [(236, 196, 164), (196, 140, 98), (122, 82, 56)]
HAIR = [[(92, 60, 34), (214, 170, 92), (60, 40, 26)],
        [(40, 28, 20), (120, 70, 36), (70, 46, 30)],
        [(24, 18, 16), (52, 36, 26), (36, 26, 20)]]
EYES = [(60, 110, 170), (80, 60, 40), (40, 30, 24)]
WHITE = (238, 236, 228)
FLOUR = (250, 248, 240)
IRON = (168, 172, 180)
IRON_DARK = (110, 114, 122)
GOLD = (236, 196, 60)
GOLD_DARK = (176, 132, 30)
LEATHER = (122, 78, 44)
LEATHER_DARK = (86, 54, 30)
BOOT = (58, 42, 32)
RED = (168, 40, 40)
RUBY = (200, 30, 50)
SAPPHIRE = (50, 90, 200)

# ---------------------------------------------------------------- characters

class Character:
    """Traits; colour() answers 'what goes at this pixel'. Subclass hooks override pieces."""

    def __init__(self, tone, *, slim=False, hair_style="short", beard=False, shirt, pants,
                 shoes=BOOT, sleeves="long", hat=None, apron=None, belt=None, seed=1):
        self.tone, self.slim = tone, slim
        self.skin, self.hair, self.eye = SKIN[tone], HAIR[tone][seed % 3], EYES[tone]
        self.hair_style, self.beard = hair_style, beard
        self.shirt, self.pants, self.shoes, self.sleeves = shirt, pants, shoes, sleeves
        self.hat, self.apron, self.belt, self.seed = hat, apron, belt, seed

    # --- base layer
    def head(self, face, x, y, w, h):
        long = self.hair_style == "long"
        if face == "top":
            return self.hair
        if face == "bottom":
            return shade(self.skin, 0.9)
        if face == "back":
            return self.hair if (long or y <= 6) else self.skin
        if face in ("left", "right"):
            if y <= (5 if long else 2):
                return self.hair
            if long and ((face == "right" and x <= 2) or (face == "left" and x >= w - 3)):
                return self.hair
            if y == 4 and ((face == "right" and x == 4) or (face == "left" and x == 3)):
                return shade(self.skin, 0.85)  # ear
            if self.beard and y >= 5 and ((face == "right" and x >= 4) or (face == "left" and x <= 3)):
                return self.hair
            return self.skin
        # front
        if y <= 1 or (y == 2 and x in (0, 7)):
            return self.hair
        if long and x in (0, 7) and y <= 6:
            return self.hair
        if y == 3 and x in (1, 2, 5, 6):
            return shade(self.hair, 0.9)  # brows
        if y == 4:
            if x in (1, 6):
                return WHITE
            if x in (2, 5):
                return self.eye
        if y == 5 and x in (3, 4):
            return shade(self.skin, 0.88)  # nose
        if y == 6 and x in (3, 4):
            return (150, 70, 66) if not self.beard else shade(self.hair, 0.7)
        if self.beard and y >= 6:
            return self.hair
        return self.skin

    def torso(self, face, x, y, w, h):
        if face in ("top", "bottom"):
            return self.shirt
        if self.belt and y == 10 and face != "top":
            return self.belt
        if face == "front" and y == 0 and x in (3, 4):
            return self.skin  # neckline
        return self.shirt

    def arm(self, face, x, y, w, h, side):
        if face == "bottom":
            return self.skin
        bare_from = 4 if self.sleeves == "short" else (0 if self.sleeves == "none" else 10)
        if face == "top":
            return self.shirt if self.sleeves != "none" else self.skin
        return self.skin if y >= bare_from else self.shirt

    def leg(self, face, x, y, w, h, side):
        if face == "bottom" or y >= 10:
            return self.shoes
        if face == "top":
            return self.pants
        return self.pants

    # --- outer layer (None = transparent)
    def hat_layer(self, face, x, y, w, h):
        hat = self.hat
        if self.hair_style == "long" and hat is None:
            if face == "back" and y <= 7:
                return self.hair
            if face in ("left", "right") and y <= 6 and ((face == "right" and x <= 3) or (face == "left" and x >= w - 4)):
                return self.hair
            return None
        if hat is None:
            return None
        kind, col = hat
        if kind == "toque":
            if face == "top":
                return FLOUR
            if face == "bottom":
                return None
            return FLOUR if y <= 1 else (shade(FLOUR, 0.88) if y == 2 else None)
        if kind == "skullcap":
            if face == "top":
                return col
            if face == "bottom":
                return None
            return col if y <= 1 else None
        if kind == "cap":
            if face == "top":
                return col
            if face == "bottom":
                return None
            if face == "front" and y == 2:
                return shade(col, 0.75)  # brim shadow
            return col if y <= 1 else None
        if kind == "helmet":
            if face == "top":
                return IRON
            if face == "bottom":
                return None
            if face == "front":
                if y <= 2:
                    return IRON if y < 2 else IRON_DARK
                if x in (3, 4) and y <= 5:
                    return IRON  # nose guard
                return None
            return (IRON if y <= 3 else (IRON_DARK if y == 4 else None)) if face != "back" else (IRON if y <= 5 else None)
        if kind == "crown":
            if face in ("top", "bottom"):
                return None
            if y == 1:
                if face == "front" and x in (3, 4):
                    return RUBY
                if face in ("left", "right") and x in (3, 4):
                    return SAPPHIRE
                return GOLD
            if y == 0:
                return GOLD if x % 2 == 0 else None
            if y == 2:
                return GOLD_DARK
            return None
        if kind == "hood":
            if face == "top" or face == "back":
                return col
            if face == "bottom":
                return None
            if face in ("left", "right"):
                return col
            return col if (y == 0 or x in (0, 7)) else None
        if kind == "headscarf":
            if face == "top":
                return col
            if face == "bottom":
                return None
            if face == "back":
                return col if y <= 4 else (self.hair if self.hair_style == "long" else None)
            return col if y <= 1 else None
        return None

    def jacket_layer(self, face, x, y, w, h):
        if self.hair_style == "long" and self.hat is None and face == "back" and y <= 3 and 1 <= x <= 6:
            return self.hair
        if self.apron and face == "front":
            col = self.apron
            if y >= 3 and 1 <= x <= 6:
                return col
            if y < 3 and x in (1, 6):
                return col  # straps
        return None

    def sleeve_layer(self, face, x, y, w, h, side):
        return None

    def pant_layer(self, face, x, y, w, h, side):
        if self.apron and face == "front" and y <= 6:
            if (side == "r" and x >= 1) or (side == "l" and x <= w - 2):
                return self.apron
        return None

    # --- dispatcher
    def colour(self, part, face, x, y, w, h):
        if part == "head":
            return self.head(face, x, y, w, h)
        if part == "hat":
            return self.hat_layer(face, x, y, w, h)
        if part == "body":
            return self.torso(face, x, y, w, h)
        if part == "jacket":
            return self.jacket_layer(face, x, y, w, h)
        side = part[0]
        if part in ("rarm", "larm"):
            return self.arm(face, x, y, w, h, side)
        if part in ("rsleeve", "lsleeve"):
            return self.sleeve_layer(face, x, y, w, h, side)
        if part in ("rleg", "lleg"):
            return self.leg(face, x, y, w, h, side)
        return self.pant_layer(face, x, y, w, h, side)


class Baker(Character):
    def __init__(self, tone):
        super().__init__(tone, shirt=(150, 104, 70), pants=(96, 74, 56), hat=("toque", None),
                         apron=FLOUR, sleeves="short", seed=tone)

    def jacket_layer(self, face, x, y, w, h):
        c = super().jacket_layer(face, x, y, w, h)
        if c is FLOUR and (x, y) in ((2, 6), (5, 8), (3, 10)):
            return (226, 214, 190)  # flour dust smudges
        return c


class Cook(Character):
    def __init__(self, tone):
        super().__init__(tone, shirt=WHITE, pants=(40, 40, 44), hat=("skullcap", WHITE), seed=tone + 1,
                         beard=tone == 1)

    def torso(self, face, x, y, w, h):
        if face == "front":
            if y <= 1 and 2 <= x <= 5:
                return RED  # neckerchief
            if y == 2 and x in (3, 4):
                return RED
            if x in (2, 5) and y in (4, 6, 8):
                return (70, 70, 76)  # double-breasted buttons
        return super().torso(face, x, y, w, h)

    def leg(self, face, x, y, w, h, side):
        if y < 10 and face not in ("bottom", "top"):
            return (40, 40, 44) if (x + y) % 2 == 0 else (210, 210, 206)  # checked trousers
        return super().leg(face, x, y, w, h, side)


class Blacksmith(Character):
    def __init__(self, tone):
        super().__init__(tone, shirt=(70, 62, 58), pants=(64, 52, 44), sleeves="short", apron=LEATHER,
                         belt=LEATHER_DARK, beard=True, hair_style="short", seed=tone + 2)

    def head(self, face, x, y, w, h):
        c = super().head(face, x, y, w, h)
        if face == "front" and (x, y) == (6, 5):
            return (60, 50, 46)  # soot smudge
        return c

    def arm(self, face, x, y, w, h, side):
        if face not in ("top", "bottom") and y >= 9:
            return LEATHER_DARK  # heavy gloves
        return super().arm(face, x, y, w, h, side)


class Merchant(Character):
    def __init__(self, tone):
        super().__init__(tone, shirt=(40, 104, 92), pants=(70, 58, 46), hat=("cap", (110, 40, 60)),
                         belt=LEATHER_DARK, seed=tone)

    def torso(self, face, x, y, w, h):
        if face == "front":
            if 1 <= y <= 9 and x in (3, 4):
                return (196, 170, 120)  # shirt under an open coat
            if y == 11 and x == 2:
                return GOLD  # coin purse
            if y == 10 and x == 2:
                return GOLD_DARK
        return super().torso(face, x, y, w, h)

    def sleeve_layer(self, face, x, y, w, h, side):
        if face not in ("top", "bottom") and y == 9:
            return GOLD_DARK  # cuff trim
        return None


class Guard(Character):
    TABARD = (40, 70, 150)

    def __init__(self, tone):
        super().__init__(tone, shirt=IRON, pants=(70, 70, 78), hat=("helmet", None), belt=LEATHER_DARK,
                         seed=tone + 1)

    def torso(self, face, x, y, w, h):
        if face in ("front", "back") and 2 <= x <= 5 and y != 10:
            if face == "front" and 4 <= y <= 6 and x in (3, 4):
                return GOLD  # crest
            return self.TABARD
        c = super().torso(face, x, y, w, h)
        if c == IRON and (x + y) % 2 == 0:
            return IRON_DARK  # mail texture
        return c

    def arm(self, face, x, y, w, h, side):
        c = super().arm(face, x, y, w, h, side)
        if c == IRON and (x + y) % 2 == 0:
            return IRON_DARK
        if face not in ("top", "bottom") and y >= 10:
            return LEATHER_DARK
        return c

    def sleeve_layer(self, face, x, y, w, h, side):
        if face != "bottom" and y <= 2:
            return IRON  # pauldron
        return None


class King(Character):
    ROBE = (140, 24, 40)
    ERMINE = (244, 242, 236)

    def __init__(self, tone):
        super().__init__(tone, shirt=self.ROBE, pants=self.ROBE, shoes=(40, 24, 24), hat=("crown", None),
                         belt=GOLD, beard=True, seed=tone)

    def torso(self, face, x, y, w, h):
        if face == "front" and 1 <= y <= 9 and x in (3, 4):
            return (60, 40, 110)  # doublet under the robe
        return super().torso(face, x, y, w, h)

    def jacket_layer(self, face, x, y, w, h):
        if y <= 1 and face != "bottom":
            if face == "top":
                return self.ERMINE
            return (20, 20, 20) if (x + 3 * y) % 4 == 0 else self.ERMINE  # ermine collar
        return None

    def sleeve_layer(self, face, x, y, w, h, side):
        if face not in ("top", "bottom") and y == 9:
            return self.ERMINE
        return None

    def pant_layer(self, face, x, y, w, h, side):
        if face not in ("top", "bottom") and y <= 9:
            return shade(self.ROBE, 0.92)  # robe falls over the legs
        if face not in ("top", "bottom") and y == 9:
            return GOLD
        return None


class Carpenter(Character):
    OVERALLS = (70, 90, 130)

    def __init__(self, tone):
        super().__init__(tone, shirt=(170, 60, 50), pants=self.OVERALLS, hat=("cap", (196, 160, 90)),
                         seed=tone + 2, beard=tone == 2)

    def torso(self, face, x, y, w, h):
        if face == "front":
            if y >= 4 and 1 <= x <= 6:
                return self.OVERALLS if not (y == 5 and x == 5) else (196, 160, 90)  # pocket pencil
            if y < 4 and x in (1, 6):
                return self.OVERALLS
        if face == "back" and x in (1, 6) or (face == "back" and y >= 7):
            return self.OVERALLS
        c = super().torso(face, x, y, w, h)
        if c == self.shirt and (x // 2 + y // 2) % 2 == 0:
            return shade(self.shirt, 0.75)  # plaid
        return c

    def arm(self, face, x, y, w, h, side):
        c = super().arm(face, x, y, w, h, side)
        if c == self.shirt and (x // 2 + y // 2) % 2 == 0:
            return shade(self.shirt, 0.75)
        return c


class Tailor(Character):
    VEST = (100, 60, 130)
    TAPE = (236, 206, 70)

    def __init__(self, tone):
        super().__init__(tone, shirt=WHITE, pants=(54, 50, 66), shoes=(30, 26, 30), seed=tone,
                         hair_style="short")

    def torso(self, face, x, y, w, h):
        if face in ("front", "left", "right", "back"):
            if face == "front" and x in (2, 5) and 0 <= y <= 8:
                return self.TAPE  # measuring tape draped round the neck
            if face == "front" and x in (3, 4):
                return WHITE if y < 2 else ((70, 50, 90) if y % 3 == 0 else WHITE)
            if y >= 1:
                return self.VEST
        return super().torso(face, x, y, w, h)

    def head(self, face, x, y, w, h):
        if face == "front" and y == 4 and x in (0, 3, 4, 7):
            return (70, 60, 50)  # spectacle frames
        return super().head(face, x, y, w, h)


VILLAGER_SHIRTS = [(70, 110, 160), (150, 76, 58), (92, 122, 70)]
VILLAGER_PANTS = [(96, 76, 54), (60, 62, 82), (112, 94, 64)]
DRESSES = [(156, 86, 124), (78, 120, 142), (176, 126, 62)]


class VillagerMan(Character):
    def __init__(self, tone):
        super().__init__(tone, shirt=VILLAGER_SHIRTS[tone], pants=VILLAGER_PANTS[tone], belt=LEATHER_DARK,
                         sleeves="short" if tone == 1 else "long", seed=tone, beard=tone == 0)


class VillagerWoman(Character):
    def __init__(self, tone):
        dress = DRESSES[tone]
        super().__init__(tone, slim=True, shirt=dress, pants=dress, hair_style="long",
                         apron=(230, 224, 206) if tone != 1 else None,
                         hat=("headscarf", (200, 180, 120)) if tone == 2 else None, seed=tone + 1)

    def leg(self, face, x, y, w, h, side):
        if y >= 9 and face not in ("top",):
            return self.shoes if y >= 10 else self.skin  # ankles below the hem
        return super().leg(face, x, y, w, h, side)

    def pant_layer(self, face, x, y, w, h, side):
        c = super().pant_layer(face, x, y, w, h, side)
        if c is None and face not in ("top", "bottom") and y <= 7:
            return shade(self.shirt, 0.94)  # skirt
        return c


OUTFITS = {
    "villager_man": VillagerMan, "villager_woman": VillagerWoman, "baker": Baker, "cook": Cook,
    "blacksmith": Blacksmith, "merchant": Merchant, "guard": Guard, "king": King,
    "carpenter": Carpenter, "tailor": Tailor,
}

# ---------------------------------------------------------------- painting

def paint(ch):
    px = [[None] * 64 for _ in range(64)]
    for part, (u, v, w, h, d, overlay) in boxes(ch.slim).items():
        for face, (fu, fv, fw, fh) in faces(u, v, w, h, d).items():
            for y in range(fh):
                for x in range(fw):
                    c = ch.colour(part, face, x, y, fw, fh)
                    if c is None:
                        continue
                    k = LIGHT[face]
                    if face in ("front", "back", "left", "right") and fh >= 8:
                        k *= 1.04 - 0.08 * (y / (fh - 1))  # light from above
                    k *= 0.96 + 0.08 * noise(fu + x, fv + y, ch.seed + ch.tone * 7)
                    px[fv + y][fu + x] = shade(c, k)
    return px


def front_view(px, slim):
    """A 16x32 flat front view (head, body, arms, legs + overlays) for the preview sheet."""
    b = boxes(slim)
    view = [[None] * 16 for _ in range(32)]
    def blit(part, ox, oy):
        u, v, w, h, d, _ = b[part]
        fu, fv, fw, fh = faces(u, v, w, h, d)["front"]
        for y in range(fh):
            for x in range(fw):
                c = px[fv + y][fu + x]
                if c is not None:
                    view[oy + y][ox + x] = c
    aw = 3 if slim else 4
    for base, over, ox, oy in (("head", "hat", 4, 0), ("body", "jacket", 4, 8),
                               ("rarm", "rsleeve", 4 - aw, 8), ("larm", "lsleeve", 12, 8),
                               ("rleg", "rpant", 4, 20), ("lleg", "lpant", 8, 20)):
        blit(base, ox, oy)
        blit(over, ox, oy)
    return view


def main():
    sheet_cols = 3
    names = list(OUTFITS)
    scale = 4
    cell_w, cell_h = 16 * scale + 8, 32 * scale + 8
    sheet = [[(40, 44, 52, 255)] * (cell_w * sheet_cols) for _ in range(cell_h * len(names))]
    count = 0
    for row, name in enumerate(names):
        for tone in range(3):
            ch = OUTFITS[name](tone)
            px = paint(ch)
            write_png(os.path.join(OUT, f"{name}_{tone}.png"), 64, 64, px)
            count += 1
            view = front_view(px, ch.slim)
            for y in range(32 * scale):
                for x in range(16 * scale):
                    c = view[y // scale][x // scale]
                    if c is not None:
                        sheet[row * cell_h + 4 + y][tone * cell_w + 4 + x] = c
    write_png(os.path.join(ROOT, "dist", "npc-skins-preview.png"), cell_w * sheet_cols, cell_h * len(names), sheet)
    print(f"Wrote {count} skins to {OUT}")


if __name__ == "__main__":
    main()
