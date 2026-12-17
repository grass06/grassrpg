"""What the soldiers of the kingdoms that were always there look like; see gen_monsters.py."""
from gen_npc_skins import GOLD, Guard, IRON, IRON_DARK, King, LEATHER_DARK, shade

CRIMSON = (150, 30, 38)
PLATE = (158, 162, 172)
PLATE_DARK = (104, 108, 120)


class Soldier(Guard):
    TABARD = CRIMSON


class Knight(Guard):
    """In plate from head to foot, with a closed helmet."""
    TABARD = (112, 22, 30)

    def __init__(self, tone):
        super().__init__(tone)
        self.pants = PLATE_DARK

    def head(self, face, x, y, w, h):
        if face == "front":
            if y == 3:
                return (18, 18, 22)  # the slit of the visor
            if y >= 4 and x in (2, 5) and y % 2 == 0:
                return (40, 42, 48)  # holes to breathe through
            if x in (3, 4):
                return shade(PLATE, 1.12)
        return shade(PLATE, 0.92 if (x + y) % 6 == 0 else 1)

    def arm(self, face, x, y, w, h, side):
        if face in ("top", "bottom"):
            return PLATE_DARK
        return PLATE_DARK if y in (4, 8) else PLATE

    def pant_layer(self, face, x, y, w, h, side):
        if face in ("top", "bottom"):
            return None
        return shade(PLATE, 1.1) if y == 5 else PLATE if y >= 6 else None


class Captain(Knight):
    """A knight with a cape and gold on the helmet, who shows their face."""
    TABARD = (34, 30, 40)

    def __init__(self, tone=1):
        super().__init__(tone)

    def head(self, face, x, y, w, h):
        if face == "front" and 2 <= x <= 5 and y >= 3:
            return Guard.head(self, face, x, y, w, h)
        if y == 2 and face not in ("top", "bottom"):
            return GOLD
        return super().head("left" if face == "front" else face, x, y, w, h)

    def jacket_layer(self, face, x, y, w, h):
        if face == "back" or face in ("left", "right", "front") and y <= 1:
            return shade(CRIMSON, 0.82 if x % 3 == 0 else 1)
        return None

    def sleeve_layer(self, face, x, y, w, h, side):
        if face != "bottom" and y <= 3:
            return GOLD if y == 3 else shade(PLATE, 1.15)
        return None

    def pant_layer(self, face, x, y, w, h, side):
        if face == "back" and y <= 8:
            return shade(CRIMSON, 0.82 if x % 3 == 0 else 1)
        return super().pant_layer(face, x, y, w, h, side)


class WarKing(King):
    """The king in armour, as he meets whoever has taken his city."""

    def torso(self, face, x, y, w, h):
        if face == "front" and 1 <= y <= 9 and 1 <= x <= 6:
            if (x, y) in ((3, 4), (4, 4), (3, 5), (4, 5), (2, 4), (5, 4)):
                return GOLD
            return PLATE_DARK if y in (3, 7) else PLATE
        return super().torso(face, x, y, w, h)

    def arm(self, face, x, y, w, h, side):
        if face not in ("top", "bottom") and y >= 4:
            return IRON_DARK if y == 6 else IRON if y < 10 else LEATHER_DARK
        return super().arm(face, x, y, w, h, side)


SKINS = {f"soldier_{t}": Soldier(t) for t in range(3)} | {f"knight_{t}": Knight(t) for t in range(3)} | {
    "captain": Captain(), "war_king": WarKing(1)}
