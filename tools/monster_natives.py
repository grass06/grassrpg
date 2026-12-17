"""Looks of the people and beasts who keep to one part of the world; gen_monsters.py draws them.

Everything here has the same shape as in gen_monsters.py: skins are Characters, models are lists of
boxes 16 units to the block with north (low z) to the front.
"""
from gen_npc_skins import Character, noise, shade

GOLD = (222, 178, 60)


def stripes(v, n, a, b):
    return a if v % n else b


class Elf(Character):
    HAIRS = [(226, 222, 206), (206, 160, 84), (116, 52, 34)]
    CLOAK = [(44, 84, 46), (58, 72, 36), (36, 74, 66)]

    def __init__(self, tone):
        super().__init__(0, hair_style="long", shirt=self.CLOAK[tone], pants=(84, 66, 44), shoes=(62, 46, 30), belt=GOLD, seed=tone + 1)
        self.skin = [(244, 214, 186), (226, 186, 150), (206, 164, 128)][tone]
        self.hair, self.eye, self.leaf = self.HAIRS[tone], (70, 190, 90), shade(self.CLOAK[tone], 1.45)

    def torso(self, face, x, y, w, h):
        if face == "front" and abs(x - 3.5) < 4 - y * 0.6 and (x == 3 - y // 2 or x == 4 + y // 2):
            return GOLD
        if face in ("front", "back") and y >= 11 - (x % 3):
            return self.leaf
        return super().torso(face, x, y, w, h)

    def jacket_layer(self, face, x, y, w, h):
        if face == "back" and y <= 11:
            return shade(self.shirt, 0.82 if (x * 3 + y) % 5 == 0 else 0.95)
        if face != "bottom" and y <= 1 + (x * 5) % 3:
            return shade(self.leaf, 0.85 + 0.3 * noise(x, y, 3))
        return super().jacket_layer(face, x, y, w, h)

    def arm(self, face, x, y, w, h, side):
        if face not in ("top", "bottom") and 6 <= y <= 9:
            return (104, 74, 44) if y != 7 else GOLD
        return super().arm(face, x, y, w, h, side)

    def sleeve_layer(self, face, x, y, w, h, side):
        return shade(self.leaf, 0.85 + 0.3 * noise(x, y, 7)) if face != "bottom" and y <= 2 + x % 2 else None


class ElfQueen(Elf):
    def __init__(self):
        super().__init__(0)
        self.shirt = (232, 236, 222)
        self.pants = (206, 216, 196)
        self.leaf = (96, 158, 92)

    def pant_layer(self, face, x, y, w, h, side):
        return None if face in ("top", "bottom") else GOLD if y == 10 else shade(self.shirt, 0.94 if x % 2 else 0.84)


class SandRaider(Character):
    SASH = [(156, 40, 36), (40, 70, 130), (120, 60, 130)]

    def __init__(self, tone):
        super().__init__(max(1, tone), shirt=(212, 186, 140), pants=(176, 146, 104), shoes=(104, 70, 42), seed=tone + 1)
        self.sash = self.SASH[tone]

    def head(self, face, x, y, w, h):
        if face in ("front", "left", "right") and y >= 5 or face == "back":
            return shade(self.sash, 0.8 if (x + y * 2) % 5 == 0 else 1)
        return super().head(face, x, y, w, h)

    def torso(self, face, x, y, w, h):
        if face not in ("top", "bottom") and y in (8, 9, 10):
            return shade(self.sash, 1 if y != 9 else 0.8)
        if face == "front" and x in (y, y + 1) and y < 8:
            return (104, 70, 42)
        return shade(self.shirt, 0.9 if (x * 2 + y) % 7 == 0 else 1)

    def pant_layer(self, face, x, y, w, h, side):
        return shade(self.shirt, 0.9 if x % 2 else 0.98) if face not in ("top", "bottom") and y <= 5 else None


class Mummy(Character):
    def __init__(self, tone):
        self.wrap = [(206, 190, 152), (186, 172, 140), (198, 176, 132)][tone]
        super().__init__(1, shirt=self.wrap, pants=self.wrap, shoes=self.wrap, seed=tone + 1)
        self.n = tone + 20

    def band(self, x, y, salt=0):
        if noise(x // 2, y // 2, self.n + salt) > 0.9:
            return (58, 44, 34)
        return shade(self.wrap, 0.72 if (y + x // 3 + salt) % 3 == 0 else 0.94 + 0.1 * noise(x, y, self.n))

    def head(self, face, x, y, w, h):
        if face == "front" and y == 4 and x in (1, 2, 5, 6):
            return (250, 214, 90) if x in (2, 5) else (40, 28, 22)
        return self.band(x, y, 1)

    def torso(self, face, x, y, w, h):
        return self.band(x, y, 2)

    def arm(self, face, x, y, w, h, side):
        return self.band(x, y, 3)

    def leg(self, face, x, y, w, h, side):
        return self.band(x, y, 4)


class Pharaoh(Character):
    BLUE = (36, 70, 150)

    def __init__(self):
        super().__init__(1, shirt=(176, 128, 90), pants=(240, 232, 206), shoes=GOLD, sleeves="none", seed=1)
        self.skin = (150, 112, 82)

    def head(self, face, x, y, w, h):
        if face == "front":
            if y == 4:
                return {1: (18, 18, 20), 2: (120, 240, 255), 5: (120, 240, 255), 6: (18, 18, 20)}.get(x, self.skin)
            if y >= 6 and x in (3, 4):
                return GOLD if y == 7 else (60, 40, 34)
            return self.skin
        return GOLD if y % 2 else self.BLUE

    def torso(self, face, x, y, w, h):
        if face != "bottom" and y <= 3:
            return [GOLD, self.BLUE, GOLD, (180, 50, 40)][y]
        if y >= 9 and face != "top":
            return GOLD if y == 9 else (240, 232, 206)
        return self.skin

    def arm(self, face, x, y, w, h, side):
        return GOLD if face not in ("top", "bottom") and y in (3, 8, 9) else self.skin

    def leg(self, face, x, y, w, h, side):
        return (GOLD if x % 4 == 1 else (240, 232, 206)) if y < 6 else self.skin if y < 10 else GOLD

    def pant_layer(self, face, x, y, w, h, side):
        return (GOLD if y % 2 else self.BLUE) if face == "front" and (side == "r" and x >= 2 or side == "l" and x <= 1) and y <= 7 else None


class BogWitch(Character):
    ROBE = [(46, 38, 58), (38, 50, 42), (60, 40, 48)]

    def __init__(self, tone):
        super().__init__(0, hair_style="long", shirt=self.ROBE[tone], pants=self.ROBE[tone], shoes=(32, 28, 30), belt=(126, 98, 50), seed=1)
        self.skin = [(126, 158, 96), (112, 146, 112), (142, 160, 92)][tone]
        self.hair, self.eye = [(164, 164, 156), (70, 84, 60), (60, 50, 56)][tone], (240, 210, 60)

    def head(self, face, x, y, w, h):
        if face == "front" and (x, y) in ((5, 6), (2, 5)):
            return shade(self.skin, 0.7)  # warts
        return super().head(face, x, y, w, h)

    def torso(self, face, x, y, w, h):
        if face == "front" and y == 6 and x in (2, 5) or face == "front" and (x, y) == (3, 8):
            return (180, 230, 110)  # little bottles
        return super().torso(face, x, y, w, h)

    def pant_layer(self, face, x, y, w, h, side):
        return None if face in ("top", "bottom") or y > 7 + (x * 3) % 4 else shade(self.shirt, 0.85 + 0.2 * noise(x, y, 4))

    def sleeve_layer(self, face, x, y, w, h, side):
        return None if face in ("top", "bottom") or y > 7 + (x * 5) % 3 else shade(self.shirt, 1.12)


class MireDead(Character):
    def __init__(self, tone):
        super().__init__(0, shirt=[(74, 78, 58), (64, 70, 74), (86, 68, 50)][tone], pants=(54, 58, 48), shoes=(88, 112, 92), seed=tone + 1)
        self.skin, self.hair, self.eye = (104, 136, 112), (48, 62, 44), (150, 255, 200)
        self.n = tone + 3

    def rot(self, colour, x, y, salt):
        k = noise(x // 2, y // 2, self.n + salt)
        return (70, 100, 44) if k > 0.82 else self.skin if k < 0.16 else colour  # moss, and holes in the cloth

    def torso(self, face, x, y, w, h):
        if face == "front" and 3 <= y <= 7 and y % 2 and 2 <= x <= 5:
            return (198, 200, 176)  # ribs
        return self.rot(super().torso(face, x, y, w, h), x, y, 1)

    def arm(self, face, x, y, w, h, side):
        return self.rot(self.shirt if y < 5 else self.skin, x, y, 2)

    def leg(self, face, x, y, w, h, side):
        return self.rot(self.pants if y < 8 else self.skin, x, y, 3)

    def jacket_layer(self, face, x, y, w, h):
        return (58, 92, 40) if face != "bottom" and y <= 4 and noise(x, 0, self.n) > 0.55 + y * 0.06 else None  # weed


class Hunter(Character):
    PAINT = [(238, 236, 226), (210, 60, 40), (240, 190, 50)]

    def __init__(self, tone):
        super().__init__(2, shirt=SKIN_DARK, pants=(70, 110, 46), shoes=SKIN_DARK, sleeves="none", seed=1)
        self.skin = [(122, 82, 56), (104, 68, 46), (140, 96, 64)][tone]
        self.paint = self.PAINT[tone]

    def head(self, face, x, y, w, h):
        if face == "front" and (y == 5 and x != 3 and x != 4 or x in (1, 6) and y >= 6):
            return self.paint
        return super().head(face, x, y, w, h)

    def torso(self, face, x, y, w, h):
        if face in ("front", "back"):
            if y in (2, 4, 6) and abs(x - 3.5) < 3.5 - y * 0.3 and x not in (3, 4):
                return self.paint
            if y <= 1 and (x + y) % 2 == 0:
                return (236, 226, 200)  # a string of teeth
        return (96, 70, 40) if y == 10 else self.skin

    def arm(self, face, x, y, w, h, side):
        return self.paint if face not in ("top", "bottom") and y in (3, 5) else (96, 70, 40) if y == 8 else self.skin

    def leg(self, face, x, y, w, h, side):
        return self.pants if y < 4 else self.paint if y == 8 else self.skin

    def pant_layer(self, face, x, y, w, h, side):
        return None if face in ("top", "bottom") or y > 5 + (x * 7) % 3 else shade((86, 140, 54), 0.75 + 0.45 * noise(x, y // 3, 6))


SKIN_DARK = (122, 82, 56)


class SkyReaver(Character):
    def __init__(self, tone):
        super().__init__(tone, shirt=(214, 226, 238), pants=(98, 122, 160), shoes=(226, 230, 236), belt=GOLD, seed=tone + 1)
        self.trim = [(90, 170, 220), (150, 130, 220), (90, 200, 190)][tone]
        self.eye = (120, 220, 255)

    def torso(self, face, x, y, w, h):
        if face == "front" and (abs(x - 3.5) + abs(y - 4) < 2.2):
            return self.trim
        if face == "front" and y in (2, 7):
            return (170, 186, 206)
        return super().torso(face, x, y, w, h)

    def jacket_layer(self, face, x, y, w, h):
        if face == "back":  # a cloak of feathers
            return shade(self.trim if (y + x % 2) % 4 == 0 else (240, 244, 250), 0.9 + 0.15 * noise(x, y, 2))
        return shade((240, 244, 250), 0.9 + 0.12 * noise(x, y, 8)) if face != "bottom" and y <= 1 + x % 2 else None

    def arm(self, face, x, y, w, h, side):
        return self.trim if face not in ("top", "bottom") and y in (6, 9) else (226, 230, 236) if y >= 6 else self.shirt

    def pant_layer(self, face, x, y, w, h, side):
        return (226, 230, 236) if face == "front" and 4 <= y <= 6 else None


class FrostRaider(Character):
    FUR = (206, 212, 218)

    def __init__(self, tone):
        super().__init__(0, shirt=(84, 98, 116), pants=(70, 74, 86), shoes=self.FUR, belt=(70, 48, 34), beard=True, seed=tone + 1)
        self.skin, self.eye = (226, 200, 190), (110, 210, 250)
        self.hair = [(196, 120, 54), (222, 214, 190), (96, 80, 70)][tone]

    def torso(self, face, x, y, w, h):
        if face not in ("top", "bottom") and y < 10:
            return shade((128, 138, 150), 0.8 if (x + y) % 2 else 1.1)  # mail
        return super().torso(face, x, y, w, h)

    def jacket_layer(self, face, x, y, w, h):
        return shade(self.FUR, 0.78 + 0.3 * noise(x, y, 5)) if face != "bottom" and (face == "back" or y <= 2 + (x * 7) % 2) else None

    def arm(self, face, x, y, w, h, side):
        return (70, 48, 34) if 7 <= y <= 9 else super().arm(face, x, y, w, h, side)

    def sleeve_layer(self, face, x, y, w, h, side):
        return shade(self.FUR, 0.78 + 0.3 * noise(x, y, 9)) if face != "bottom" and y <= 2 else None

    def pant_layer(self, face, x, y, w, h, side):
        return shade(self.FUR, 0.78 + 0.3 * noise(x, y, 4)) if face not in ("top", "bottom") and y >= 8 else None


class Ember(Character):
    def __init__(self, tone):
        super().__init__(tone, shirt=(44, 34, 36), pants=(36, 30, 32), shoes=(28, 24, 26), belt=(150, 60, 24), seed=1)
        self.n = tone + 11
        self.skin, self.eye = (92, 72, 66), (255, 190, 60)

    def crack(self, colour, x, y, salt, much=0.1):
        k = abs(noise(x // 2, y // 2, self.n + salt) - 0.5 + 0.25 * (noise(x, y, self.n + salt) - 0.5))
        return (255, 120, 30) if k < much * 0.5 else (170, 56, 20) if k < much else colour

    def head(self, face, x, y, w, h):
        return self.crack(super().head(face, x, y, w, h), x, y, 1, 0.07) if not (face == "front" and y == 4) else super().head(face, x, y, w, h)

    def torso(self, face, x, y, w, h):
        if face == "front" and abs(x - 3.5) < 2 and 3 <= y <= 6 and abs(x - 3.5) + abs(y - 4.5) < 2.6:
            return (255, 170, 50)  # the mark
        return self.crack(super().torso(face, x, y, w, h), x, y, 2, 0.06)

    def arm(self, face, x, y, w, h, side):
        return self.crack(super().arm(face, x, y, w, h, side), x, y, 3, 0.06 if y < 8 else 0.2)

    def leg(self, face, x, y, w, h, side):
        return self.crack(super().leg(face, x, y, w, h, side), x, y, 4, 0.06)

    def pant_layer(self, face, x, y, w, h, side):
        return None if face in ("top", "bottom") or y > 8 + (x * 3) % 3 else (190, 70, 24) if y >= 8 else self.shirt


class EmberLord(Ember):
    def __init__(self):
        super().__init__(0)
        self.shirt = self.pants = self.shoes = (34, 30, 40)
        self.skin = (46, 38, 44)

    def crack(self, colour, x, y, salt, much=0.1):
        return super().crack(colour, x, y, salt, 0.2)

    def jacket_layer(self, face, x, y, w, h):
        return None if face == "bottom" or y > 2 else (74, 66, 82)

    def sleeve_layer(self, face, x, y, w, h, side):
        return None if face == "bottom" or y > 3 else (255, 130, 40) if y == 3 else (74, 66, 82)


class Hollow(Character):
    PALE = (222, 222, 214)

    def __init__(self, tone):
        self.suit = [(58, 60, 64), (72, 66, 62), (48, 54, 58)][tone]
        super().__init__(0, shirt=self.suit, pants=self.suit, shoes=(40, 40, 42), seed=1)
        self.skin = self.PALE
        self.n = tone + 5

    def head(self, face, x, y, w, h):
        if face == "front":
            if y in (3, 4, 5) and x in (1, 2, 5, 6) and not (y == 3 and x in (1, 6)):
                return (14, 14, 16)  # nothing in there
            if y == 7 and 2 <= x <= 5 or y == 6 and x in (2, 5):
                return (60, 56, 56)
        return shade(self.PALE, 0.88 + 0.14 * noise(x, y, self.n))

    def torso(self, face, x, y, w, h):
        if face == "front" and x in (3, 4) and y <= 5:
            return self.PALE if y < 5 else (90, 88, 86)
        return shade(self.suit, 0.8 + 0.3 * noise(x, y // 4, self.n))

    def arm(self, face, x, y, w, h, side):
        return self.PALE if y >= 7 + (x * 3) % 2 or face == "bottom" else shade(self.suit, 0.8 + 0.3 * noise(x, y // 4, self.n + 1))

    def leg(self, face, x, y, w, h, side):
        return shade(self.suit if y < 9 else (40, 40, 42), 0.75 + 0.3 * noise(x, y // 4, self.n + 2))

    def jacket_layer(self, face, x, y, w, h):
        return None if face in ("top", "bottom") or noise(x, 1, self.n) < 0.45 or y < 6 else shade(self.suit, 0.7)


class Outlaw(Character):
    PONCHO = [((150, 62, 38), (222, 178, 96)), ((62, 88, 92), (214, 200, 170)), ((118, 92, 52), (170, 50, 36))]

    def __init__(self, tone):
        super().__init__(tone, shirt=(196, 182, 152), pants=(66, 80, 110), shoes=(92, 58, 34), belt=(70, 44, 28), beard=tone == 1, seed=tone + 1)
        self.main, self.stripe = self.PONCHO[tone]

    def head(self, face, x, y, w, h):
        if self.tone != 1 and face in ("front", "left", "right") and y >= 5:
            return shade(self.stripe, 0.8 if (x + y) % 4 == 0 else 1)
        return super().head(face, x, y, w, h)

    def weave(self, x, y):
        return self.stripe if y % 5 == 3 or y % 5 == 1 and x % 2 else self.main

    def jacket_layer(self, face, x, y, w, h):
        if face == "bottom" or face == "front" and y < 2 and x in (3, 4):
            return None
        return self.weave(x, y) if face == "top" or y <= 6 + (3 - abs(x - 3.5)) else None

    def sleeve_layer(self, face, x, y, w, h, side):
        return self.weave(x, y) if face != "bottom" and y <= 5 else None


class VoidKnight(Character):
    PLATE = (34, 26, 46)

    def __init__(self, tone):
        super().__init__(0, shirt=self.PLATE, pants=(28, 22, 38), shoes=(22, 18, 30), belt=(150, 60, 190), seed=1)
        self.skin, self.hair, self.eye = (26, 20, 34), (26, 20, 34), (236, 120, 255)
        self.glow = [(214, 90, 250), (130, 110, 250), (250, 110, 190)][tone]

    def head(self, face, x, y, w, h):
        return self.glow if face == "front" and y == 4 and x in (1, 2, 5, 6) else shade(self.PLATE, 0.8 + 0.3 * noise(x, y, 3))

    def torso(self, face, x, y, w, h):
        if face == "front" and (x in (3, 4) and 2 <= y <= 8 or y == 4 and 1 <= x <= 6):
            return self.glow if x in (3, 4) else shade(self.glow, 0.6)
        return shade(self.PLATE, 1.3 if y in (1, 6) else 1)

    def arm(self, face, x, y, w, h, side):
        return shade(self.glow, 0.7) if y == 6 and face not in ("top", "bottom") else shade(self.PLATE, 1.25 if y >= 8 else 1)

    def sleeve_layer(self, face, x, y, w, h, side):
        return None if face == "bottom" or y > 3 else shade(self.glow, 0.8) if y == 3 else shade(self.PLATE, 1.6)

    def jacket_layer(self, face, x, y, w, h):
        return shade((70, 30, 96), 0.8 + 0.2 * (x % 2)) if face == "back" else None


def three(name, cls):
    return {f"{name}_{t}": cls(t) for t in range(3)}


SKINS = (three("elf", Elf) | three("sand_raider", SandRaider) | three("mummy", Mummy) | three("bog_witch", BogWitch)
         | three("mire_dead", MireDead) | three("hunter", Hunter) | three("sky_reaver", SkyReaver) | three("frost_raider", FrostRaider)
         | three("ember", Ember) | three("hollow", Hollow) | three("outlaw", Outlaw) | three("void_knight", VoidKnight)
         | {"elf_queen": ElfQueen(), "pharaoh": Pharaoh(), "ember_lord": EmberLord()})

MATERIALS = {
    "hyena": (190, 152, 96), "hyena_dark": (92, 66, 44), "hyena_light": (216, 190, 142),
    "ice_fur": (222, 232, 240), "ice_fur_dark": (150, 178, 204), "ice_fur_light": (244, 248, 252),
    "panther": (38, 36, 44), "panther_dark": (24, 22, 30), "panther_light": (62, 58, 70),
    "shell": (176, 112, 44), "shell_dark": (112, 66, 30), "shell_light": (218, 160, 84),
    "yeti": (226, 232, 238), "yeti_dark": (170, 186, 204), "yeti_skin": (112, 136, 164),
    "troll": (122, 108, 92), "troll_dark": (84, 74, 66), "lichen": (150, 158, 84),
    "magma_rock": (50, 40, 42), "magma_rock_dark": (34, 28, 32), "glow_lava": (255, 128, 32), "glow_ice": (120, 220, 255),
    "ear": (238, 206, 176), "gold": (226, 180, 62), "leaf": (86, 148, 70), "silver": (206, 220, 222), "bark": (92, 70, 48),
    "linen": (222, 206, 168), "linen_dark": (164, 52, 44), "lapis": (40, 76, 160), "hide": (60, 50, 66), "hide_dark": (40, 34, 46),
    "bone": (228, 220, 196), "feather": (238, 244, 250), "feather_blue": (104, 176, 222), "red_feather": (204, 56, 40),
    "ash": (46, 40, 44), "ash_dark": (30, 26, 30), "felt": (122, 82, 48), "felt_dark": (78, 50, 32),
    "obsidian": (34, 26, 48), "glow_void": (222, 110, 255), "glow_bog": (170, 240, 90), "ice": (160, 206, 236), "glow_sun": (255, 226, 120),
}


def build(c, mid, turn, beast):
    """Models, made with gen_monsters.py's own helpers. Returns beasts, weapons and hats."""

    def recolour(source, name, colours):
        return {k.replace(source, name, 1): [dict(e, mat=colours.get(e["mat"], e["mat"])) for e in v]
                for k, v in beast.items() if k.startswith(source)}

    out = {}
    out |= recolour("wolf", "hyena", {"fur": "hyena", "fur_dark": "hyena_dark", "fur_light": "hyena_light"})
    out |= recolour("wolf", "icewolf", {"fur": "ice_fur", "fur_dark": "ice_fur_dark", "fur_light": "ice_fur_light", "eye": "glow_ice"})
    out |= recolour("wolf", "panther", {"fur": "panther", "fur_dark": "panther_dark", "fur_light": "panther_light", "eye": "glow_bog"})
    # A cat has no ruff or hackles, small round ears and a long tail.
    out["panther_body"] = [mid(3.2, 5, 11, 1, 16, "panther"), mid(3.7, 5, 11.6, 0, 5, "panther_dark"), mid(2.6, 4.6, 5.2, 2, 15, "panther_light"),
                           mid(3.5, 5.4, 11.3, 12.4, 16.4, "panther_dark")]
    out["panther_head"] = [mid(3, 6.6, 12, 1.2, 7.4, "panther"), mid(2, 6.8, 9.4, -1, 1.2, "panther_light"), mid(0.8, 8.8, 9.6, -1.4, -0.8, "nose"),
                           c(5.3, 6.8, 9.8, 10.7, 0.9, 1.3, "glow_bog"), c(9.2, 10.7, 9.8, 10.7, 0.9, 1.3, "glow_bog"),
                           c(5, 6.8, 12, 13.4, 4, 5.2, "panther_dark"), c(9.2, 11, 12, 13.4, 4, 5.2, "panther_dark"),
                           c(6.6, 7, 6, 6.9, -0.9, -0.4, "fang"), c(9, 9.4, 6, 6.9, -0.9, -0.4, "fang")]
    out["panther_tail"] = [mid(0.8, 7.4, 9, 7.6, 16, "panther", turn(-22.5, "x", 8, 8, 8)), mid(0.9, 7.3, 9.1, 16, 22, "panther_dark", turn(-22.5, "x", 8, 8, 8))]
    golem = {"rock": "yeti", "rock_dark": "yeti_dark", "moss": "yeti", "moss_light": "yeti_dark", "glow": "glow_ice", "wood": "yeti"}
    out |= recolour("colossus", "yeti", golem)
    out["yeti_body"] = [e for e in out["yeti_body"] if e["mat"] != "glow_ice"][:7] + [mid(6, 5, 15, 1.4, 2.4, "yeti_skin")]
    out["yeti_head"] += [c(1.6, 3.6, 12, 14, 3, 6, "horn"), c(0, 1.8, 13, 18, 3.4, 5.6, "horn"), c(12.4, 14.4, 12, 14, 3, 6, "horn"),
                         c(14.2, 16, 13, 18, 3.4, 5.6, "horn"), mid(3.2, 7.4, 11.6, -0.4, 0.4, "yeti_skin"),
                         c(5.4, 6.2, 5.6, 8, -1.4, -0.6, "fang"), c(9.8, 10.6, 5.6, 8, -1.4, -0.6, "fang")]
    out["yeti_arm"] += [c(4 + i * 2.6, 5 + i * 2.6, -17.4, -15.2, 3, 4.4, "claw") for i in range(3)]
    out |= recolour("colossus", "troll", {"rock": "troll", "rock_dark": "troll_dark", "moss": "lichen", "moss_light": "lichen", "glow": "troll_dark"})
    out["troll_head"] += [c(5, 6.6, 9.4, 10.8, -0.9, 0.3, "eye"), c(9.4, 11, 9.4, 10.8, -0.9, 0.3, "eye"), mid(1.2, 7, 10, -3, 0, "troll_dark"),
                          c(4.4, 5.6, 5.6, 8.6, -1.8, -0.6, "fang"), c(10.4, 11.6, 5.6, 8.6, -1.8, -0.6, "fang")]
    out |= recolour("colossus", "magma", {"rock": "magma_rock", "rock_dark": "magma_rock_dark", "moss": "glow_lava", "moss_light": "glow_lava",
                                          "glow": "glow_sun", "wood": "magma_rock"})
    # A scorpion, low and broad; its tail arches over its back with the sting to the front.
    out["scorpion_body"] = [mid(5, 5, 9, -2, 6, "shell"), mid(4.2, 4.6, 9.6, 6, 12, "shell_dark"), mid(3.4, 5, 9, 12, 17, "shell"),
                            mid(5.3, 8.4, 9.4, -1, 1, "shell_light"), mid(4.5, 9, 10, 7.4, 8.8, "shell_light"),
                            c(5.4, 6.8, 8.6, 9.9, -2.6, -1.8, "eye"), c(9.2, 10.6, 8.6, 9.9, -2.6, -1.8, "eye"),
                            c(6, 7.2, 4.6, 6.4, -4, -2, "fang"), c(8.8, 10, 4.6, 6.4, -4, -2, "fang")]
    out["scorpion_tail"] = [mid(1.9, 6.4, 10, 7, 13, "shell_dark"), mid(1.8, 9, 15, 11.4, 15, "shell"), mid(1.7, 14.4, 20, 11, 14.4, "shell_dark"),
                            mid(1.6, 18.6, 22, 6.6, 12, "shell"), mid(1.5, 18, 21.4, 1.6, 7, "shell_dark"), mid(1.8, 15.4, 19, -1.6, 2.2, "shell_light"),
                            mid(0.6, 12.4, 15.6, -2.2, -0.8, "claw")]
    out["scorpion_claw"] = [mid(1.1, 7, 9.2, 1, 8.6, "shell_dark"), mid(2.3, 6.2, 10, -5, 1.4, "shell"), c(5.6, 7.2, 6.8, 9.4, -10.4, -5, "shell_light"),
                            c(9, 10.4, 6.8, 9.4, -9.4, -5, "shell_light")]
    out["scorpion_leg"] = [c(1.4, 8, 8, 9.4, 7.3, 8.7, "shell_dark"), c(0.4, 1.8, 3, 9.4, 7.3, 8.7, "shell")]

    weapons = {
        "elf_blade": [mid(0.7, -4, 2, 7.3, 8.7, "bark"), mid(1.6, 2, 3.2, 6.6, 9.4, "gold"), c(7, 9, 3, 12, 7.6, 8.4, "silver"),
                      c(7.6, 9.8, 11, 18, 7.6, 8.4, "silver"), c(8.6, 10.8, 17, 23, 7.65, 8.35, "silver"), c(10, 11.4, 22, 26, 7.7, 8.3, "silver"),
                      c(6.6, 7.2, 4, 9, 7.8, 8.2, "leaf")],
        "scimitar": [mid(0.7, -4, 2, 7.3, 8.7, "grip"), mid(2, 2, 3, 6.8, 9.2, "gold"), c(6.8, 9.2, 3, 10, 7.6, 8.4, "steel"),
                     c(7.4, 10.6, 10, 16, 7.6, 8.4, "steel"), c(8.8, 12.6, 15, 20, 7.6, 8.4, "steel"), c(11, 14, 19, 23, 7.7, 8.3, "steel")],
        "spear": [mid(0.6, -14, 20, 7.4, 8.6, "wood"), mid(0.9, 17, 19, 7.1, 8.9, "grip"), mid(1.8, 20, 23, 7.6, 8.4, "steel"),
                  mid(1.1, 23, 26, 7.6, 8.4, "steel"), mid(0.5, 26, 28, 7.7, 8.3, "steel"), c(9, 10.2, 13.4, 17.4, 7.6, 8.4, "red_feather")],
        "bog_staff": [mid(0.8, -10, 17, 7.2, 8.8, "bark"), c(5.6, 7.4, 15, 22, 7.2, 8.8, "bark"), c(8.6, 10.4, 15, 23, 7.2, 8.8, "bark"),
                      c(6.6, 8.4, 22, 24.4, 7.2, 8.8, "bark"), c(7.2, 9.2, 17.4, 20.6, 7, 9, "glow_bog")],
        "fire_staff": [mid(0.8, -10, 17, 7.2, 8.8, "ash"), mid(2.2, 16, 17.4, 5.8, 10.2, "gold"), mid(1.7, 17.6, 22, 6.3, 9.7, "glow_lava"),
                       mid(1, 22, 25, 7, 9, "glow_sun"), c(5, 6, 17, 22.6, 7.4, 8.6, "ash"), c(10, 11, 17, 22.6, 7.4, 8.6, "ash")],
        "frost_axe": [mid(0.8, -6, 20, 7.2, 8.8, "wood"), mid(1, -2, 4, 7, 9, "grip"), c(8.8, 12, 12, 19, 7.4, 8.6, "steel"),
                      c(12, 14.6, 10, 21, 7.5, 8.5, "ice"), c(14.6, 15.6, 9, 22, 7.7, 8.3, "glow_ice"), c(4.6, 7.2, 14, 17, 7.4, 8.6, "steel_dark")],
        "ember_sword": [mid(0.8, -5, 2, 7.2, 8.8, "ash"), mid(2.6, 2, 3.4, 6.8, 9.2, "obsidian"), mid(1.5, 3.4, 20, 7.5, 8.5, "ash_dark"),
                        mid(0.5, 4, 22, 7.3, 8.7, "glow_lava"), mid(1, 20, 24, 7.6, 8.4, "ash_dark"), c(9.4, 10.6, 8, 10, 7.6, 8.4, "ash_dark"),
                        c(5.4, 6.6, 13, 15, 7.6, 8.4, "ash_dark")],
        "sun_staff": [mid(0.8, -10, 18, 7.2, 8.8, "gold"), mid(0.9, 2, 4, 7.1, 8.9, "lapis"), mid(0.9, 12, 14, 7.1, 8.9, "lapis"),
                      mid(3, 18, 24, 7.5, 8.5, "gold"), mid(1.8, 19.2, 22.8, 7.2, 8.8, "glow_sun"), mid(0.6, 24, 26.4, 7.5, 8.5, "gold"),
                      c(3, 5, 20.4, 21.6, 7.5, 8.5, "gold"), c(11, 13, 20.4, 21.6, 7.5, 8.5, "gold")],
        "void_blade": [mid(0.8, -5, 2, 7.2, 8.8, "obsidian"), mid(2.8, 2, 3.2, 7, 9, "obsidian"), mid(1.7, 3.2, 18, 7.5, 8.5, "obsidian"),
                       mid(0.6, 3.2, 24, 7.3, 8.7, "glow_void"), mid(1.1, 18, 23, 7.6, 8.4, "obsidian")],
    }
    hats = {
        "elf_ears": [c(-3, 1.2, 6.6, 9, 7.4, 9, "ear"), c(-5.6, -3, 8, 10.2, 8, 9.4, "ear"), c(14.8, 19, 6.6, 9, 7.4, 9, "ear"), c(19, 21.6, 8, 10.2, 8, 9.4, "ear"),
                     mid(7.3, 11.4, 12.4, 0.7, 15.3, "gold"), mid(1, 10.8, 13.2, 0.2, 1, "leaf")],
        "antler_crown": [c(-3, 1.2, 6.6, 9, 7.4, 9, "ear"), c(-5.6, -3, 8, 10.2, 8, 9.4, "ear"), c(14.8, 19, 6.6, 9, 7.4, 9, "ear"), c(19, 21.6, 8, 10.2, 8, 9.4, "ear"),
                         mid(7.5, 12, 13.8, 0.5, 15.5, "gold"), mid(1.2, 12.4, 16, 0, 1.2, "glow_bog"),
                         c(2.4, 4, 13.8, 20, 6, 7.6, "bark"), c(0, 2.4, 18, 19.4, 6, 7.6, "bark"), c(-1, 0.6, 18, 25, 6, 7.6, "bark"), c(2.8, 4.4, 20, 27, 6, 7.6, "bark"),
                         c(12, 13.6, 13.8, 20, 6, 7.6, "bark"), c(13.6, 16, 18, 19.4, 6, 7.6, "bark"), c(15.4, 17, 18, 25, 6, 7.6, "bark"), c(11.6, 13.2, 20, 27, 6, 7.6, "bark"),
                         c(-1.6, 1.2, 24, 26.4, 5.4, 8.2, "leaf"), c(14.8, 17.6, 24, 26.4, 5.4, 8.2, "leaf"), c(2, 5.2, 26, 28, 5.4, 8.2, "leaf"), c(10.8, 14, 26, 28, 5.4, 8.2, "leaf")],
        "turban": [mid(7.9, 10.6, 14.4, 0.1, 15.9, "linen"), mid(7.2, 14.4, 17, 1, 15, "linen"), mid(5, 17, 18.6, 3, 13, "linen"), mid(8.1, 12, 13, -0.1, 16.1, "linen_dark"),
                   mid(1.1, 12, 15.4, -0.7, 0.3, "gold"), mid(3, 1, 11, 15.4, 16.6, "linen")],
        "nemes": [mid(7.6, 10.4, 16.4, 0.4, 15.6, "gold"), mid(7.8, 11.2, 12.2, 0.2, 15.8, "lapis"), mid(7.8, 13.6, 14.6, 0.2, 15.8, "lapis"),
                  c(-2, 1, -2, 12, 2, 14, "gold"), c(15, 18, -2, 12, 2, 14, "gold"), c(-2.2, 1.2, 1, 2.6, 1.8, 14.2, "lapis"), c(14.8, 18.2, 1, 2.6, 1.8, 14.2, "lapis"),
                  c(-2.2, 1.2, 5, 6.6, 1.8, 14.2, "lapis"), c(14.8, 18.2, 5, 6.6, 1.8, 14.2, "lapis"), mid(7.4, -1, 12, 14.8, 16, "gold"),
                  mid(0.8, 12.4, 18, -0.9, 0.6, "gold"), mid(1.3, 16, 18.6, -1.6, 0, "lapis"), mid(0.9, -4, 1.4, 0.4, 2, "lapis")],
        "witch_hat": [mid(12, 12, 13.2, -4, 20, "hide"), mid(6.6, 13.2, 17.6, 1.4, 14.6, "hide_dark"), mid(6.8, 13.2, 14.8, 1.2, 14.8, "glow_bog"),
                      mid(4.8, 17.6, 21.6, 4, 13.4, "hide_dark"), mid(3, 21.6, 25, 7, 13.6, "hide_dark"), mid(1.6, 24, 27, 10.4, 16.4, "hide_dark")],
        "skull_mask": [mid(6.4, 5, 14.6, -0.6, 1.4, "bone"), mid(7.3, 11, 16, 0.6, 15.4, "bone"), c(3.6, 6.4, 7.6, 10, -1, 0, "ash_dark"), c(9.6, 12.4, 7.6, 10, -1, 0, "ash_dark"),
                       mid(3.4, 1.6, 5, -0.8, 1.2, "bone"), c(3, 4.4, 16, 25, 5, 6.2, "red_feather"), c(5.6, 7, 16, 27, 5, 6.2, "leaf"), c(9, 10.4, 16, 27, 5, 6.2, "leaf"),
                       c(11.6, 13, 16, 25, 5, 6.2, "red_feather"), mid(0.8, 16, 28, 5, 6.2, "gold")],
        "winged_helm": [mid(7.3, 9.8, 16.4, 0.7, 15.3, "silver"), mid(7.6, 9.4, 11, 0.4, 15.6, "gold"), mid(0.9, 4.6, 10.6, 0, 1.2, "gold"),
                        c(-1, 0.8, 10, 16, 7, 14, "feather"), c(-2, -0.6, 13, 20, 9, 17, "feather"), c(-2.8, -1.6, 16, 23, 12, 19, "feather_blue"),
                        c(15.2, 17, 10, 16, 7, 14, "feather"), c(16.6, 18, 13, 20, 9, 17, "feather"), c(17.6, 18.8, 16, 23, 12, 19, "feather_blue")],
        "fur_helm": [mid(7.5, 10.4, 13, 0.5, 15.5, "ice_fur"), mid(6.8, 13, 16.6, 1.2, 14.8, "steel_dark"), mid(7.9, 9.4, 11.4, 0.1, 15.9, "ice_fur_dark"),
                     c(-1.6, 1.4, 13, 15.4, 6.6, 9.4, "horn"), c(-3.4, -1.4, 14, 20, 6.8, 9.2, "horn"), c(14.6, 17.6, 13, 15.4, 6.6, 9.4, "horn"), c(17.4, 19.4, 14, 20, 6.8, 9.2, "horn"),
                     mid(0.8, 5.4, 10, 0, 1.2, "steel")],
        "ember_hood": [mid(7.5, 14.6, 16.6, 0, 15.6, "ash"), mid(7.5, 0, 14.6, 14.5, 15.9, "ash"), c(0.1, 1.4, 0, 14.6, 1, 14.5, "ash"), c(14.6, 15.9, 0, 14.6, 1, 14.5, "ash"),
                       mid(7.5, 12.6, 14.6, -0.4, 1.4, "ash_dark"), mid(7.7, 13, 13.7, -0.6, 0, "glow_lava"), mid(4.4, 16.4, 18.6, 4, 14, "ash_dark"), mid(2.4, 18.4, 21, 7, 16, "ash_dark")],
        "burning_crown": [mid(7.6, 11, 14, 0.4, 15.6, "obsidian"), mid(7.8, 12.2, 13, 0.2, 15.8, "glow_lava")]
                         + [c(x, x + 1.8, 14, 14 + t, z, z + 1.8, "obsidian") for x, z, t in
                            ((0.4, 0.4, 7), (7.1, 0.2, 9), (13.8, 0.4, 7), (0.4, 7.1, 6), (13.8, 7.1, 6), (0.4, 13.8, 7), (7.1, 13.8, 8), (13.8, 13.8, 7))]
                         + [c(x, x + 1, 14 + t, 17 + t, z, z + 1, "glow_lava") for x, z, t in ((0.8, 0.8, 7), (7.5, 0.6, 9), (14.2, 0.8, 7), (0.8, 14.2, 7), (7.5, 14.2, 8), (14.2, 14.2, 7))]
                         + [c(-2, 0.6, 2, 11, 5, 11, "obsidian"), c(15.4, 18, 2, 11, 5, 11, "obsidian")],
        "wide_hat": [mid(11, 12.4, 13.4, -3, 19, "felt"), mid(6.6, 13.4, 18.4, 1.6, 14.4, "felt"), mid(6.8, 13.4, 14.8, 1.4, 14.6, "felt_dark"), mid(2.4, 18.4, 19, 3, 13, "felt_dark"),
                     c(-4.6, -3, 13, 14.6, -1, 17, "felt"), c(19, 20.6, 13, 14.6, -1, 17, "felt"), mid(0.8, 13.6, 14.8, 1, 1.6, "gold")],
        "void_helm": [mid(7.4, 10.6, 16.6, 0.6, 15.4, "obsidian"), mid(7.4, 0.8, 7.2, 0, 1.4, "obsidian"), c(0.4, 1.4, 1, 10.6, 1, 15, "obsidian"), c(14.6, 15.6, 1, 10.6, 1, 15, "obsidian"),
                      mid(0.7, 16, 23, 2, 14, "glow_void"), c(0, 2, 15, 24, 5, 8, "obsidian"), c(14, 16, 15, 24, 5, 8, "obsidian"), mid(0.6, 1, 7, -0.3, 0.2, "glow_void")],
    }
    return out, weapons, hats


SCORPION_LIMBS = [("scorpion_body", 0, 0.4, 0), ("scorpion_tail", 0, 0.5, -0.5), ("scorpion_claw", 0.34, 0.4, 0.5), ("scorpion_claw", -0.34, 0.4, 0.5)]
