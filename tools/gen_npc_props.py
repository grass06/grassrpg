#!/usr/bin/env python3
"""Generate GrassRPG's 3D NPC hats: block-model geometry worn in a mannequin's head slot.

    python tools/gen_npc_props.py

Writes, for each hat:
  resourcepack/assets/grassrpg/items/hat/<hat>.json         item definition (what item_model points at)
  resourcepack/assets/grassrpg/models/item/hat/<hat>.json   the 3D model (cuboid elements)
  resourcepack/assets/grassrpg/textures/item/hat/<mat>.png  16x16 material textures
and dist/npc-hats-preview.png, front and side silhouettes over a head outline, to check fit.

Coordinates: anything in the head slot is drawn 0.625 blocks across, centred on the head, so in
model units (16 = that box) the 8-pixel head spans 1.6..14.4 on every axis. North (low z) is the
face. Hat bands sit just outside the head and skin overlay (1.0..15.0); brims and crowns are free
to reach past it (model limits are -16..32).
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_npc_skins import write_png, noise, shade  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "resourcepack", "assets", "grassrpg")

MATERIALS = {
    "linen": (242, 240, 232), "linen_shadow": (214, 210, 198),
    "gold": (232, 190, 56), "gold_dark": (170, 124, 28),
    "ruby": (196, 28, 48), "sapphire": (48, 86, 200), "velvet": (128, 22, 40),
    "iron": (170, 174, 182), "iron_dark": (112, 116, 124),
    "felt": (74, 58, 46), "band_dark": (36, 28, 24), "feather": (186, 52, 44),
    "wool_cap": (120, 96, 64), "beret": (92, 52, 124),
    "straw": (222, 190, 108), "ribbon": (170, 48, 44),
}


def texture(name, base):
    px = [[None] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            k = 0.92 + 0.14 * noise(x, y, sum(map(ord, name)))
            if name == "straw" and (x + y) % 3 == 0:
                k *= 0.86  # weave
            if name == "linen" and x % 4 == 0:
                k *= 0.95  # pleats
            px[y][x] = shade(base, k)
    return px


def box(f, t, mat, rot=None):
    return {"from": list(f), "to": list(t), "mat": mat, "rot": rot}


HATS = {
    "toque_tall": [
        box((1.0, 12.4, 1.0), (15.0, 15.6, 15.0), "linen_shadow"),
        box((2.0, 15.6, 2.0), (14.0, 21.0, 14.0), "linen"),
        box((0.8, 21.0, 0.8), (15.2, 25.0, 15.2), "linen"),
        box((2.6, 25.0, 2.6), (13.4, 26.4, 13.4), "linen"),
    ],
    "toque_short": [
        box((1.0, 12.8, 1.0), (15.0, 15.6, 15.0), "linen_shadow"),
        box((2.0, 15.6, 2.0), (14.0, 18.4, 14.0), "linen"),
        box((1.4, 18.4, 1.4), (14.6, 20.4, 14.6), "linen"),
    ],
    "crown": [
        box((2.0, 14.4, 2.0), (14.0, 16.6, 14.0), "velvet"),
        box((1.0, 13.6, 1.0), (15.0, 17.0, 2.0), "gold"),
        box((1.0, 13.6, 14.0), (15.0, 17.0, 15.0), "gold"),
        box((1.0, 13.6, 2.0), (2.0, 17.0, 14.0), "gold"),
        box((14.0, 13.6, 2.0), (15.0, 17.0, 14.0), "gold"),
        # points: three a side
        *[box((x, 17.0, 1.0), (x + 1.6, 19.6, 2.0), "gold") for x in (1.0, 7.2, 13.4)],
        *[box((x, 17.0, 14.0), (x + 1.6, 19.6, 15.0), "gold") for x in (1.0, 7.2, 13.4)],
        box((1.0, 17.0, 7.2), (2.0, 19.6, 8.8), "gold"),
        box((14.0, 17.0, 7.2), (15.0, 19.6, 8.8), "gold"),
        box((7.0, 14.4, 0.6), (9.0, 16.2, 1.0), "ruby"),
        box((0.6, 14.4, 7.0), (1.0, 16.2, 9.0), "sapphire"),
        box((15.0, 14.4, 7.0), (15.4, 16.2, 9.0), "sapphire"),
        box((7.6, 16.6, 7.6), (8.4, 18.4, 8.4), "gold_dark"),  # orb on top of the velvet
    ],
    "kettle_helm": [
        box((1.0, 10.0, 1.0), (15.0, 16.4, 15.0), "iron"),
        box((3.0, 16.4, 3.0), (13.0, 17.6, 13.0), "iron"),
        box((-1.6, 9.4, -1.6), (17.6, 10.2, 17.6), "iron_dark"),  # wide brim
        box((7.4, 17.6, 4.0), (8.6, 18.4, 12.0), "iron_dark"),  # ridge
    ],
    "felt_hat": [
        box((-1.8, 13.2, -1.8), (17.8, 14.0, 17.8), "felt"),
        box((2.4, 14.0, 2.4), (13.6, 18.6, 13.6), "felt"),
        box((2.3, 14.0, 2.3), (13.7, 15.0, 13.7), "band_dark"),
        box((13.7, 14.6, 5.0), (14.3, 21.0, 6.6), "feather", {"angle": -22.5, "axis": "z", "origin": [14, 14.6, 5.8]}),
    ],
    "flat_cap": [
        box((1.0, 12.8, 1.0), (15.0, 15.4, 15.0), "wool_cap"),
        box((1.6, 15.4, 1.2), (14.4, 16.2, 14.8), "wool_cap"),
        box((2.4, 12.6, -2.4), (13.6, 13.4, 1.0), "wool_cap"),  # visor
    ],
    "beret": [
        box((1.2, 13.8, 1.2), (14.8, 15.2, 14.8), "beret"),
        box((0.4, 15.2, 0.8), (15.6, 16.6, 15.6), "beret"),
        box((7.5, 16.6, 7.5), (8.5, 17.4, 8.5), "band_dark"),
    ],
    "straw_hat": [
        box((-2.6, 13.0, -2.6), (18.6, 13.8, 18.6), "straw"),
        box((2.6, 13.8, 2.6), (13.4, 17.8, 13.4), "straw"),
        box((2.5, 13.8, 2.5), (13.5, 14.8, 13.5), "ribbon"),
    ],
}


def model_json(elements):
    used = sorted({e["mat"] for e in elements})
    out = {"textures": {"particle": f"grassrpg:item/hat/{used[0]}"} | {m: f"grassrpg:item/hat/{m}" for m in used},
           "elements": [], "display": {
               "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
               "gui": {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [0.5, 0.5, 0.5]},
               "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
           }}
    for e in elements:
        f, t = e["from"], e["to"]
        w, h, d = t[0] - f[0], t[1] - f[1], t[2] - f[2]
        def uv(a, b):
            return [0, 0, round(min(16, max(1, a)), 2), round(min(16, max(1, b)), 2)]
        faces = {
            "north": {"uv": uv(w, h)}, "south": {"uv": uv(w, h)},
            "east": {"uv": uv(d, h)}, "west": {"uv": uv(d, h)},
            "up": {"uv": uv(w, d)}, "down": {"uv": uv(w, d)},
        }
        for face in faces.values():
            face["texture"] = "#" + e["mat"]
        el = {"from": f, "to": t, "faces": faces}
        if e.get("rot"):
            el["rotation"] = e["rot"]
        out["elements"].append(el)
    return out


def preview(path):
    """Front (x,y) and side (z,y) silhouettes per hat, with the head outlined, 8 px per model unit / 2."""
    s = 4  # pixels per model unit
    lo, hi = -4, 28
    cell = (hi - lo) * s
    names = list(HATS)
    W, H = cell * 2 + 12, (cell + 8) * len(names)
    img = [[(40, 44, 52, 255)] * W for _ in range(H)]
    for row, name in enumerate(names):
        for col, (ax, depth) in enumerate(((0, 2), (2, 0))):  # front: x across, z depth; side: z across
            ox, oy = col * (cell + 12), row * (cell + 8)
            def put(u, v, c):
                px, py = int((u - lo) * s), int((hi - v) * s)
                if 0 <= px < cell and 0 <= py < cell:
                    img[oy + py][ox + px] = c
            # head outline
            for u in range(int(1.6 * 10), int(14.4 * 10)):
                for v in (1.6, 14.4):
                    put(u / 10, v, (120, 120, 120, 255))
                    put(v, u / 10, (120, 120, 120, 255))
            # far-to-near so nearer boxes paint over
            for e in sorted(HATS[name], key=lambda e: -e["from"][depth] if col == 0 else -e["to"][depth]):
                c = shade(MATERIALS[e["mat"]] + (255,), 1.0)
                f, t = e["from"], e["to"]
                for ui in range(int(f[ax] * s), int(t[ax] * s)):
                    for vi in range(int(f[1] * s), int(t[1] * s)):
                        put(ui / s, vi / s, c)
    write_png(path, W, H, img)


def main():
    for mat, col in MATERIALS.items():
        write_png(os.path.join(ASSETS, "textures", "item", "hat", f"{mat}.png"), 16, 16, texture(mat, col))
    for name, elements in HATS.items():
        mpath = os.path.join(ASSETS, "models", "item", "hat", f"{name}.json")
        ipath = os.path.join(ASSETS, "items", "hat", f"{name}.json")
        os.makedirs(os.path.dirname(mpath), exist_ok=True)
        os.makedirs(os.path.dirname(ipath), exist_ok=True)
        with open(mpath, "w", encoding="utf-8", newline="\n") as f:
            json.dump(model_json(elements), f, indent=2)
        with open(ipath, "w", encoding="utf-8", newline="\n") as f:
            json.dump({"model": {"type": "minecraft:model", "model": f"grassrpg:item/hat/{name}"}}, f, indent=2)
    preview(os.path.join(ROOT, "dist", "npc-hats-preview.png"))
    print(f"Wrote {len(HATS)} hats and {len(MATERIALS)} materials")


if __name__ == "__main__":
    main()
