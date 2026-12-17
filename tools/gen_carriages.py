#!/usr/bin/env python3
"""Generate the carriages: the body, the pole or shafts, and the wheels of each.

    python tools/gen_carriages.py

Writes items|models|textures .../carriage/* and dist/carriages-preview.png. Boxes are given in blocks,
with the carriage facing +z, y up from the ground and x to its left; Carriage.java puts the parts back
together, so MIDDLE and the wheels' places must match CarriageKind.java.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_monsters as gm  # noqa: E402
import gen_npc_props as props  # noqa: E402
from gen_npc_skins import noise, shade, write_png  # noqa: E402

UP = 1.5  # a model reaches a block and a half from its middle, so parts are drawn around this height

MATERIALS = {
    "cart_wood": (134, 98, 60), "cart_dark": (92, 64, 40), "cart_iron": (92, 94, 100), "cart_sack": (196, 172, 122),
    "coach_red": (124, 28, 36), "coach_dark": (56, 22, 26), "coach_gold": (224, 178, 66), "coach_black": (34, 32, 36),
    "coach_velvet": (62, 72, 132), "coach_leather": (86, 54, 34), "coach_lantern": (255, 214, 120), "rein": (52, 36, 26),
}
gm.MATERIALS |= MATERIALS
gm.GLOWING.add("coach_lantern")


def texture(name, base):
    seed = sum(map(ord, name))
    px = [[None] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            k = 0.94 + 0.1 * noise(x, y, seed)
            if name in ("cart_wood", "cart_dark"):  # planks
                k = (0.72 if y % 4 == 3 else 0.9) + 0.2 * noise(x // 5, y, seed)
            elif name == "cart_sack":
                k = 0.84 + 0.2 * ((x + y) % 2)
            elif name == "coach_lantern":
                k = 1
            px[y][x] = shade(base, k)
    return px


def maker(middle):
    """Boxes for a model whose middle is at height UP and {@code middle} blocks forward."""
    def b(x1, x2, y1, y2, z1, z2, mat, rot=None):
        f = (8 - x2 * 16, 8 + (y1 - UP) * 16, 8 - (z2 - middle) * 16)
        t = (8 - x1 * 16, 8 + (y2 - UP) * 16, 8 - (z1 - middle) * 16)
        if rot:
            angle, axis, oy, oz = rot
            rot = {"angle": angle, "axis": axis, "origin": [8, 8 + (oy - UP) * 16, 8 - (oz - middle) * 16]}
        return props.box([round(v, 3) for v in f], [round(v, 3) for v in t], mat, rot)

    def both(x1, x2, *rest):
        return [b(x1, x2, *rest), b(-x2, -x1, *rest)]
    return b, both


def wheel(radius, rim, spoke, hub):
    r, out = radius * 16, []
    half = r * 0.4143
    for angle in (0, 45):
        rot = None if not angle else {"angle": 45, "axis": "x", "origin": [8, 8, 8]}
        w = 0.8 if not angle else 0.79  # a hair apart, so that faces don't flicker where they overlap
        out += [props.box((8 - w, 8 - r, 8 - half), (8 + w, 8 - r + 1.5, 8 + half), rim, rot),
                props.box((8 - w, 8 + r - 1.5, 8 - half), (8 + w, 8 + r, 8 + half), rim, rot),
                props.box((8 - w, 8 - half, 8 - r), (8 + w, 8 + half, 8 - r + 1.5), rim, rot),
                props.box((8 - w, 8 - half, 8 + r - 1.5), (8 + w, 8 + half, 8 + r), rim, rot),
                props.box((8 - w * .6, 8 - r + 1, 7.5), (8 + w * .6, 8 + r - 1, 8.5), spoke, rot),
                props.box((8 - w * .55, 7.5, 8 - r + 1), (8 + w * .55, 8.5, 8 + r - 1), spoke, rot)]
    return out + [props.box((6.4, 6.6, 6.6), (9.6, 9.4, 9.4), hub)]


def cart():
    b, both = maker(0)
    body = [
        b(-.75, .75, .74, .84, -1.35, .8, "cart_wood"),
        *both(.69, .77, .84, 1.22, -1.35, .3, "cart_wood"), *both(.67, .79, 1.2, 1.28, -1.38, .32, "cart_dark"),
        b(-.7, .7, .84, 1.16, -1.36, -1.28, "cart_wood"), b(-.7, .7, .84, 1.2, .24, .32, "cart_wood"),
        *both(.66, .8, .7, 1.34, -1.4, -1.3, "cart_dark"), *both(.66, .8, .7, 1.34, .22, .32, "cart_dark"),
        *both(.4, .52, .62, .74, -1.3, .9, "cart_dark"), b(-.86, .86, .54, .66, -.36, -.24, "cart_iron"),
        b(-.72, .72, 1.2, 1.3, .3, .72, "cart_wood"), *both(.58, .68, .84, 1.2, .4, .6, "cart_dark"),
        b(-.72, .72, 1.5, 1.66, .26, .32, "cart_wood"), *both(.6, .68, 1.3, 1.56, .26, .32, "cart_dark"),
        b(-.6, -.08, .84, 1.3, -.4, .12, "cart_wood"), b(-.63, -.05, 1.0, 1.08, -.43, .15, "cart_iron"),  # a crate
        b(.1, .5, .84, 1.2, -.3, .08, "cart_sack"), b(.18, .42, 1.2, 1.28, -.22, 0, "cart_sack"),
        b(-.5, .5, .84, .94, -1.2, -.7, "cart_sack"),  # something soft to sit on
    ]
    b, both = maker(2.2)
    pole = [*both(.4, .47, .92, .99, .72, 3.3, "cart_dark"), b(-.5, .5, .86, .94, .9, 1.0, "cart_dark"),
            *both(.3, .42, .9, 1.02, 2.7, 2.8, "cart_iron"),
            *both(.2, .22, 1.58, 1.61, .95, 3.4, "rein")]
    return body, pole


def coach():
    b, both = maker(0)
    body = [
        b(-.72, .72, .64, .74, -.82, .72, "coach_black"),
        *both(.68, .75, .72, 1.28, -.8, .7, "coach_red"), *both(.67, .77, 1.28, 1.34, -.82, .72, "coach_gold"),
        *both(.67, .77, .7, .75, -.82, .72, "coach_gold"),
        b(-.7, .7, .72, 2.46, -.82, -.76, "coach_red"), b(-.7, .7, .72, 1.5, .66, .72, "coach_red"),
        b(-.7, .7, 2.2, 2.46, .66, .72, "coach_red"),
        *both(.66, .76, .72, 2.5, -.84, -.72, "coach_dark"), *both(.66, .76, .72, 2.5, .62, .74, "coach_dark"),
        *both(.69, .755, .74, 2.48, -.3, -.24, "coach_dark"), *both(.69, .755, .74, 2.48, .3, .36, "coach_dark"),
        *both(.69, .745, 2.3, 2.48, -.8, .7, "coach_red"),
        *both(.75, .79, 1.08, 1.14, .2, .28, "coach_gold"), *both(.75, .775, .84, 1.2, -.2, .26, "coach_dark"),
        b(-.82, .82, 2.48, 2.58, -.92, .84, "coach_black"), b(-.7, .7, 2.58, 2.68, -.76, .68, "coach_black"),
        *both(.8, .85, 2.46, 2.52, -.95, .87, "coach_gold"), b(-.85, .85, 2.46, 2.52, .82, .87, "coach_gold"),
        b(-.85, .85, 2.46, 2.52, -.95, -.9, "coach_gold"),
        b(-.66, .66, .92, 1.08, -.74, -.28, "coach_velvet"), b(-.66, .66, 1.08, 1.7, -.76, -.66, "coach_velvet"),
        # the box the driver sits on
        b(-.6, .6, .72, 1.3, .74, 1.04, "coach_dark"), b(-.62, .62, 1.3, 1.4, .74, 1.14, "coach_leather"),
        b(-.6, .6, .7, .78, 1.04, 1.46, "coach_black"), b(-.6, .6, .76, 1.02, 1.42, 1.48, "coach_red"),
        # trunk, lanterns, axles
        b(-.6, .6, .7, 1.2, -1.36, -.86, "coach_leather"), b(-.62, .62, 1.06, 1.12, -1.38, -.86, "coach_gold"),
        *both(.3, .38, .7, 1.22, -1.38, -.86, "coach_gold"),
        *both(.77, .9, 1.6, 1.82, .66, .79, "coach_lantern"), *both(.75, .92, 1.82, 1.88, .64, .81, "coach_gold"),
        *both(.75, .92, 1.55, 1.6, .64, .81, "coach_gold"),
        b(-.84, .84, .42, .5, .96, 1.04, "cart_iron"), b(-.84, .84, .5, .6, -.9, -.8, "cart_iron"),
        *both(.3, .4, .5, .7, -1.0, 1.1, "coach_black"),
    ]
    b, both = maker(2.75)
    pole = [b(-.05, .05, .78, .88, 1.3, 4.1, "coach_dark"), b(-.85, .85, .8, .88, 2.0, 2.08, "coach_dark"),
            b(-.6, .6, .92, 1.0, 4.04, 4.12, "coach_dark"), b(-.04, .04, .86, .96, 4.04, 4.12, "coach_gold"),
            *both(.2, .23, .96, 1.01, 2.04, 3.9, "rein"), *both(.89, .92, .96, 1.01, 2.04, 3.9, "rein"),
            *both(.2, .92, .8, 1.0, 2.0, 2.06, "coach_dark"),
            *both(.36, .38, 1.6, 1.63, 1.5, 4.1, "rein"), *both(.72, .74, 1.6, 1.63, 1.5, 4.1, "rein")]
    return body, pole


def icon(body, wheels):
    """The whole carriage in one model, small enough to fit."""
    k, out = 0.5, []
    for elements, x, y, z in [(body, 0, UP, 0)] + wheels:
        dx, dy, dz = -x * 16, (y - UP) * 16, -z * 16
        for e in elements:
            def at(p):
                return [round(8 + (v - 8 + d) * k, 3) for v, d in zip(p, (dx, dy, dz))]
            out.append(props.box(at(e["from"]), at(e["to"]), e["mat"], e["rot"] and dict(e["rot"], origin=at(e["rot"]["origin"]))))
    return out


def write(name, elements, display=None):
    out = props.model_json(elements)
    out["textures"] = {k: v.replace("item/hat/", "item/carriage/") for k, v in out["textures"].items()}
    out["display"] = display or {"fixed": {"scale": [1, 1, 1]}}
    for el, e in zip(out["elements"], elements):
        if e["mat"] in gm.GLOWING:
            el["light_emission"] = 14
    for folder, data in ((("models", "item"), out), (("items",), {"model": {"type": "minecraft:model", "model": f"grassrpg:item/carriage/{name}"}})):
        target = os.path.join(props.ASSETS, *folder, "carriage", f"{name}.json")
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, indent=2)


def main():
    folder = os.path.join(props.ASSETS, "textures", "item", "carriage")
    os.makedirs(folder, exist_ok=True)
    for name, colour in MATERIALS.items():
        write_png(os.path.join(folder, f"{name}.png"), 16, 16, texture(name, colour))
    big, rear, front = (wheel(.62, "cart_dark", "cart_wood", "cart_iron"), wheel(.56, "coach_black", "coach_red", "coach_gold"),
                        wheel(.46, "coach_black", "coach_red", "coach_gold"))
    sets = {
        "cart": (*cart(), 2.2, [(big, s * .9, .62, -.3) for s in (1, -1)]),
        "coach": (*coach(), 2.75, [(rear, s * .9, .56, -.85) for s in (1, -1)] + [(front, s * .9, .46, 1.0) for s in (1, -1)]),
    }
    write("cart_wheel", big)
    write("coach_wheel_rear", rear)
    write("coach_wheel_front", front)
    views = []
    for name, (body, pole, middle, wheels) in sets.items():
        write(f"{name}_body", body)
        write(f"{name}_pole", pole)
        write(name, icon(body, wheels), {
            "gui": {"rotation": [25, 215, 0], "translation": [0, 1, 0], "scale": [0.72, 0.72, 0.72]},
            "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
            "firstperson_righthand": {"rotation": [0, 60, 0], "translation": [1, 2, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 3, 1], "scale": [0.4, 0.4, 0.4]},
            "fixed": {"scale": [0.8, 0.8, 0.8]}})
        parts = [(body, 0, UP, 0), (pole, 0, UP, middle)] + wheels
        views += [gm.render(parts, 420, 90, a, 1.2) for a in (0.7, 2.4)]
    sheet = [sum((v[y] for v in row), []) for row in (views[:2], views[2:]) for y in range(420)]
    write_png(os.path.join(props.ROOT, "dist", "carriages-preview.png"), 840, 840, sheet)
    print("Wrote", ", ".join(sets))


if __name__ == "__main__":
    main()
