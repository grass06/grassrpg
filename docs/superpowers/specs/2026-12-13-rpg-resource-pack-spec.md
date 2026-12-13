# GrassRPG — Resource Pack Spec (the ChatGPT hand-off)

*Date: 2026-12-13. This is the art manifest for GrassRPG. It specifies the PNG assets and their
placement. Hand this file to an image generator (ChatGPT) to produce the PNGs and drop them into the
`resourcepack/` skeleton. The integration work listed in §7 is still required before the plugin uses
the art in game.*

---

## 1. How custom visuals work here (so the art is generated to fit)

GrassRPG is a **plugin + resource pack**, no client mod. Two vanilla mechanisms carry all the custom
look; everything ChatGPT makes is a PNG for one of them:

1. **`custom_model_data` item textures.** The plugin puts a normal carrier item (we use
   `minecraft:paper`) into a GUI slot or onto a display-entity NPC, and sets a `CustomModelData`
   number. The pack maps that number to a custom texture+model. This covers **icons, GUI buttons,
   coins, job badges, NPC/enemy appearances, the combat dummy** — anything that is "an item that
   looks like X."
2. **Bitmap-font GUI backgrounds.** Fully custom menu backgrounds are drawn by a **font provider**:
   each full-screen GUI image is a glyph at a private-use codepoint, and the plugin renders it by
   setting the inventory **title** to that glyph (shifted into place with negative-space glyphs).
   This covers the **crafting-minigame and shop screens**.

ChatGPT only needs to produce **PNG images** to the sizes and style below. The model JSON, font
provider JSON, and `custom_model_data` assignments are plugin-side plumbing (see §7) — ChatGPT does
**not** need to write those, but the filenames/keys here are the contract both sides use.

---

## 2. Style guide

- **Theme:** medieval-fantasy, warm and readable, matching vanilla Minecraft's palette so custom and
  vanilla items sit together without clashing.
- **Small item/icon resolution:** author at **32×32** (2× vanilla) for crispness; keep shapes simple
  and high-contrast so they read at inventory size. 16×16 is acceptable if 32× is hard.
- **Character cutouts:** author at **128×128**, full-body and front-facing, with transparent
  background. They are flat paper-doll sprites displayed on item models, not detailed portraits.
- **GUI backgrounds:** see §4 for exact pixel sizes. Flat, UI-style shading (not painterly).
- **Format:** PNG, RGBA, transparent background (except GUI backgrounds, which may be opaque within
  their frame). No text baked into icons (localized by the plugin). No drop shadows outside the
  sprite bounds.
- **Palette anchor:** stone greys, parchment/tan, iron/steel, gold/copper/silver/platinum metallics,
  deep royal blue and crimson for heraldry.

---

## 3. Icon & sprite manifest (`custom_model_data` textures)

Small icons below are 32×32 PNGs on the `paper` carrier. NPC, enemy, ally, and training-dummy cutouts
are 128×128 PNGs. The **CMD** column is the planned stable id the plugin will set; the **file** goes
under `resourcepack/assets/grassrpg/textures/item/`.

### Currency (coins) — CMD 1000–1009
| CMD  | file | description |
|------|------|-------------|
| 1000 | `coin_copper.png`   | a single copper coin, warm brown-orange |
| 1001 | `coin_silver.png`   | a silver coin, cool grey-white |
| 1002 | `coin_gold.png`     | a gold coin, bright yellow-gold |
| 1003 | `coin_platinum.png` | a platinum coin, pale blue-white, subtly fancier |
| 1004 | `purse.png`         | a small drawstring coin pouch |

### Job badges — CMD 1100–1109
| CMD  | file | description |
|------|------|-------------|
| 1100 | `job_baker.png`      | a baker's paddle with a loaf, or a wheat-and-bread badge |
| 1101 | `job_cook.png`       | a chef's toque / cooking pot |
| 1102 | `job_blacksmith.png` | an anvil with a hammer |
| 1103 | `job_adventurer.png` | a sword-and-shield crest (future job) |

### GUI widgets — CMD 1200–1229 (used inside the crafting/shop GUIs as clickable items)
| CMD  | file | description |
|------|------|-------------|
| 1200 | `btn_craft.png`      | a "craft" / hammer-strike button face |
| 1201 | `btn_confirm.png`    | a green check button |
| 1202 | `btn_cancel.png`     | a red cross button |
| 1203 | `btn_buy.png`        | a coin-with-plus "buy" button |
| 1204 | `btn_sell.png`       | a coin-with-arrow "sell" button |
| 1205 | `arrow_right.png`    | a recipe/flow arrow |
| 1206 | `slot_locked.png`    | a padlock overlay for a locked (level-gated) slot |
| 1207 | `quality_star_on.png`  | a filled quality star (quality 1–5) |
| 1208 | `quality_star_off.png` | an empty quality star |
| 1209 | `meter_fill.png`     | a progress/heat meter fill segment |
| 1210 | `meter_empty.png`    | an empty meter segment |

### NPC appearances — CMD 2000–2029 (display-entity rigs; author as a flat "paper-doll" item icon that reads as the character)
| CMD  | file | description |
|------|------|-------------|
| 2000 | `npc_villager_man.png`   | a common village man |
| 2001 | `npc_villager_woman.png` | a common village woman |
| 2002 | `npc_child.png`          | a village child |
| 2003 | `npc_baker.png`          | the baker (apron + hat) |
| 2004 | `npc_cook.png`           | the cook |
| 2005 | `npc_blacksmith.png`     | the blacksmith |
| 2006 | `npc_merchant.png`       | a shopkeeper/merchant |
| 2007 | `npc_guard.png`          | a kingdom guard in light armor |
| 2008 | `npc_king.png`           | a crowned ruler (for "First King" flavor) |

### Enemies / allies / training — CMD 2100–2119
| CMD  | file | description |
|------|------|-------------|
| 2100 | `enemy_bandit.png`     | a rough bandit with a dagger |
| 2101 | `enemy_brute.png`      | a large armored brute |
| 2102 | `enemy_wolf.png`       | a hostile wolf/beast |
| 2103 | `ally_soldier.png`     | a friendly soldier |
| 2110 | `combat_dummy.png`     | a straw/wood training dummy on a post |

### Heraldry & titles — CMD 3000–3019
| CMD  | file | description |
|------|------|-------------|
| 3000 | `banner_kingdom_generic.png` | a blank heraldic banner/shield to tint |
| 3001 | `title_first_king.png`       | a crown emblem for the "First King" title |
| 3002 | `crest_war.png`              | crossed-swords war emblem |
| 3003 | `crest_peace.png`            | olive-branch / truce emblem |

> New entries just continue the numbering in their range. Keep filenames exactly as above.

---

## 4. GUI background manifest (bitmap-font screens)

Each is a single PNG sized for a **double chest GUI** reference of **176×222**, authored at
**2× = 352×444** for crispness. Keep the usable item-slot grid clear (the plugin places real item
slots over the art); decorate the frame, header band, and side panels. Put these under
`resourcepack/assets/grassrpg/textures/gui/`.

| file | screen | notes |
|------|--------|-------|
| `gui_bakery.png`     | Baker crafting minigame | oven/hearth theme; a header band for a title, a 3×? slot area, a quality-star row, a craft button zone |
| `gui_kitchen.png`    | Cook crafting minigame  | kitchen/pot theme; same layout skeleton |
| `gui_forge.png`      | Blacksmith crafting minigame | anvil/forge theme; include a "heat meter" strip |
| `gui_shop.png`       | Market / shop screen    | market-stall theme; buy column + sell column + a coin balance band |
| `gui_generic.png`    | Fallback panel          | a neutral parchment panel usable by any menu |

Design each with a **transparent margin** so only the panel itself is opaque, and leave a clearly
empty rectangular region where the item slots sit. At 2× scale, double-chest slots are 36×36 pixels
with an 8-pixel left inset; align the empty grid to the actual inventory layout. A one-page layout
mock (slot area boxed, header boxed, button zone boxed) per screen is ideal.

> Combat skills are intentionally **not** a GUI (per the brief — combat skills are checked
> non-GUI, in chat/actionbar), so no combat screen is needed.

---

## 5. Pack metadata & structure

See the `resourcepack/` skeleton included alongside this spec. Layout:

```
resourcepack/
  pack.mcmeta                 # currently targets the repository's Minecraft 1.21.4 client baseline
  pack.png                    # 128×128 pack icon (a GrassRPG crest)
  assets/grassrpg/textures/item/   # all §3 icons
  assets/grassrpg/textures/gui/    # all §4 backgrounds
  assets/grassrpg/font/            # (plugin-authored) negative-space + GUI glyph provider
  assets/grassrpg/models/item/     # (plugin-authored) custom_model_data models
```

`pack.png`: a 128×128 crest/logo for the pack list — a shield or crown over "GR" is fine.

---

## 6. What ChatGPT should deliver (checklist)

- [x] Every small icon PNG in §3 (32×32, transparent, named exactly, in `textures/item/`).
- [x] Every character cutout PNG in §3 (128×128, transparent, named exactly, in `textures/item/`).
- [x] Every PNG in §4 (352×444, named exactly, in `textures/gui/`), each with a layout that leaves
      the slot grid clear.
- [x] `pack.png` (128×128 crest).
- [ ] A consistent style across the set (same light direction, outline weight, palette).
- Do **not** bake in text, and keep everything inside the sprite bounds (no outer glow).

The files are present at the requested names and dimensions. They were exported as approximate
crops from a generated concept atlas; review the character/icon alpha edges and crop framing, and
redesign the GUI slot areas to match the actual inventory layouts before treating the pack as final.

---

## 7. Plugin-side wiring (NOT ChatGPT's job — tracked here for the implementer)

When the art lands, the plugin side still needs:
- `assets/grassrpg/models/item/<name>.json` for each CMD texture, plus the `paper` item model
  dispatching on `custom_model_data`. This repository currently targets Paper 1.21.4, which uses
  the `items/` item-model definitions and `range_dispatch` system; re-check the format if the
  supported Minecraft client version changes.
- A `font/default.json` (or custom provider) mapping private-use codepoints to each `gui/*.png`,
  plus negative-space glyphs for positioning.
- Replacing the current vanilla stand-ins with CMD-tagged `paper`:
  - NPC baker (`ItemDisplay` of `BREAD`) → `paper` + CMD 2003; talking villagers (`Villager` mob) →
    `ItemDisplay` `paper` + a `npc_*` CMD; combat dummy (`BlockDisplay`) → `paper` + CMD 2110.
  - Crafting/shop commands → open a real inventory whose title is the GUI glyph, slots tagged with
    widget-CMD `paper` items.
- A `/rpg pack` or server `resource-pack` entry to serve the built zip (host it; Pterodactyl can
  serve a static file, or use a URL).

This section is the TODO that converts "art exists" into "art shows up in game."

### 7a. Status (updated 2026-12-13)

**Done:**
- ✅ `assets/grassrpg/models/item/<name>.json` generated for all 38 CMD textures, and
  `assets/minecraft/items/paper.json` dispatches on `custom_model_data` (1.21.4 `range_dispatch`).
- ✅ `assets/grassrpg/font/gui.json` bitmap provider maps the 5 GUI backgrounds to `U+E000..U+E004`
  (ascent/height are a starting guess — **tune in-game**, these cannot be eyeballed from code).
- ✅ `dev.minigame.rpg.visual.PackTextures` holds the whole CMD registry as constants + a
  `paper(cmd)` factory. The **baker NPC** now renders via `PackTextures.paper(NPC_BAKER)` as the
  reference wiring (plugin builds + enables clean).
- ✅ `resourcepack/build.py` (+ `build.sh`) zips a ready pack (pack.mcmeta at root, READMEs excluded).
- ✅ **Talking NPCs** are `ItemDisplay` + `paper` + a role-mapped `npc_*` CMD (VERTICAL billboard),
  with a `TextDisplay` nameplate and an `Interaction` hitbox. **Merchants** (`/rpg npc merchant`)
  use `npc_merchant` the same way. The **combat dummy** is an `ItemDisplay` of `combat_dummy` (2110).
- ✅ **Crafting GUI** (`/rpg craft`, title glyph `U+E000..U+E002`) and **shop GUI** (merchant
  right-click or admin `/rpg shop`, title glyph `U+E003`, `purse` CMD as the balance widget).

**Still to do (needs an in-game client to validate — recommend testing the pack first):**
- Tune the font ascent/height so the GUI panels line up with the slots; tune sprite scale/height
  (`1.6×`, raised 1.0 block) and nameplate height (2.2) once seen in-game.
- Use the widget CMDs (`btn_*`, `quality_star_*`, `meter_*`) inside the GUIs instead of vanilla
  items/glass panes once the background alignment is known.
- Tint `banner_kingdom_generic` per kingdom; show coin/job/title icons where useful.
- **Serve the pack**: host `GrassRPG-resourcepack.zip` and set the server `resource-pack` URL (or a
  `/rpg pack` command). On SwiftServers, host the file and point `server.properties` at its URL.

**Version caveat:** `pack.mcmeta` and the model format target **Paper 1.21.4** (the pom's target,
`pack_format` 46). The local smoke server was a newer "26.3" build; if you deploy there, bump
`pack_format` to that version (and re-check the item-model format) or the pack loads with a
"different version" warning.
