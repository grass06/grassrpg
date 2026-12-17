#!/usr/bin/env python3
"""Builds the menu backgrounds from the painted panels in tools/gui_art.

The paintings have slots of their own that match no real chest, so only their banner and frame are
used: the middle is redrawn with a slot exactly where Minecraft puts each one. Everything is drawn at
two pixels to a GUI pixel and cut into four tiles, as a font page only holds 256x256.

Writes textures/gui/*.png and font/gui.json. Glyphs and shifts must match GuiFont.java.
"""
import json, os, random
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "resourcepack", "assets", "grassrpg")
OUT = os.path.join(ASSETS, "textures", "gui")
SIDE = 14            # GUI pixels the frame sticks out left and right of the 176 wide window
WIDTH = 176 + 2 * SIDE
BELOW = 6            # and below it
TITLE_X, TITLE_BASE = 8, 13
PAPER = (232, 205, 158)

# name: rows of slots, pixels above the window, how much of the painting is banner, slots that are used
CRAFT = [10, 11, 12, 13, 14, 15, 16]
GOODS = [r * 9 + c for r in range(1, 5) for c in range(1, 8)]
PANELS = {
    "bakery": (3, 36, 140, CRAFT),
    "kitchen": (3, 36, 140, CRAFT),
    "forge": (3, 36, 114, CRAFT),
    "shop": (6, 18, 120, GOODS + [45, 47, 49, 53]),
    "generic": (3, 36, 110, CRAFT),
}


def slot(d, x, y):
    """One 18x18 slot whose item sits at x, y; canvas pixels."""
    a, b = x - 2, y - 2
    d.rectangle([a, b, a + 35, b + 35], fill=(92, 64, 38))
    d.rectangle([a + 2, b + 2, a + 35, b + 35], fill=(250, 232, 192))
    d.rectangle([a + 2, b + 2, a + 33, b + 33], fill=(168, 138, 100))


def panel(name):
    rows, above, banner, used = PANELS[name]
    art = Image.open(os.path.join(HERE, "gui_art", f"gui_{name}.png")).convert("RGBA")
    # The paintings sit off centre, with specks at their edges: keep the columns that are mostly painted.
    solid = art.getchannel("A").point(lambda v: 255 if v > 128 else 0)
    wide = [x for x in range(352) if sum(solid.crop((x, 0, x + 1, 444)).getdata()) > 255 * 222]
    art = art.crop((wide[0] - 3, 0, wide[-1] + 4, solid.crop((wide[0], 0, wide[-1], 444)).getbbox()[3]))
    window = 114 + rows * 18
    height = above + window + BELOW
    img = Image.new("RGBA", (WIDTH * 2, height * 2))
    top = (above + 35) * 2

    # Minecraft's own window is underneath, and must not show through gaps in the frame.
    ImageDraw.Draw(img).rectangle([SIDE * 2, (above + 4) * 2, (SIDE + 176) * 2 - 1, (above + window) * 2 - 1], fill=(58, 38, 24))

    def put(y1, y2, at, tall):
        img.alpha_composite(art.crop((0, y1, art.width, y2)).resize((WIDTH * 2, tall), Image.LANCZOS), (0, at))

    put(0, banner, 0, top)
    rest = height * 2 - top
    if name == "shop":  # its arrows and button would be stretched, so only the plain parts are
        put(banner, 188, top, 80)
        put(250, 262, top + 80, rest - 80 - 160)
        put(262 + 10, art.height, height * 2 - 160, 160)
    else:
        put(banner, art.height, top, rest)

    # The sheet of paper everything lies on.
    def at(x, y):
        return (x + SIDE) * 2, (y + above) * 2
    d = ImageDraw.Draw(img)
    (x1, y1), (x2, y2) = at(3, 36), at(173, window - 2)
    d.rectangle([x1 - 2, y1 - 2, x2 + 2, y2 + 2], fill=(74, 48, 28))
    d.rectangle([x1, y1, x2, y2], fill=PAPER)
    rng = random.Random(name)
    for _ in range(900):
        x, y, s = rng.randrange(x1, x2 - 6), rng.randrange(y1, y2 - 2), rng.choice((-7, -4, 5))
        d.rectangle([x, y, x + rng.randrange(2, 7), y + 1], fill=tuple(c + s for c in PAPER))
    d.rectangle([x1, y1, x2, y2], outline=(205, 172, 122), width=2)

    for s in used:
        slot(d, *at(8 + s % 9 * 18, 18 + s // 9 * 18))
    inv = rows * 18 + 31
    for i in range(27):
        slot(d, *at(8 + i % 9 * 18, inv + i // 9 * 18))
    for i in range(9):
        slot(d, *at(8 + i * 18, inv + 58))
    return img, above


def main():
    os.makedirs(OUT, exist_ok=True)
    providers = [{"type": "space", "advances": {
        "\ue100": -(SIDE + TITLE_X),         # from where titles start to the panel's left edge
        "\ue101": -1,                         # glyphs have a pixel of air after them
        "\ue102": -(WIDTH + 1),               # back to the left edge for the lower half
        "\ue103": -(WIDTH + 1) + SIDE + TITLE_X,  # back to where titles start
        "\ue104": 1, "\ue105": 8,
    }}]
    for n, name in enumerate(PANELS):
        img, above = panel(name)
        w, h = img.width // 2, img.height // 2
        assert w <= 255 and h <= 255 and h % 2 == 0, (name, w, h)
        for t in range(4):
            tile = img.crop((t % 2 * w, t // 2 * h, t % 2 * w + w, t // 2 * h + h))
            if tile.getpixel((w - 1, h - 1))[3] == 0:
                tile.putpixel((w - 1, h - 1), (0, 0, 0, 1))  # or the font thinks the glyph is narrower
            file = f"{name}_{t}.png"
            tile.save(os.path.join(OUT, file))
            providers.append({"type": "bitmap", "file": f"grassrpg:gui/{file}", "height": h // 2,
                              "ascent": TITLE_BASE + above - t // 2 * (h // 2), "chars": [chr(0xE000 + 4 * n + t)]})
    with open(os.path.join(ASSETS, "font", "gui.json"), "w", newline="\n") as f:
        json.dump({"providers": providers}, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    main()
