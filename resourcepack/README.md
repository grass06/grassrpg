# GrassRPG Resource Pack

Art for the GrassRPG plugin. **The image manifest, sizes, and art direction are defined in
[`docs/superpowers/specs/2026-12-13-rpg-resource-pack-spec.md`](../docs/superpowers/specs/2026-12-13-rpg-resource-pack-spec.md)** —
generate the PNGs listed there and drop them into the folders below.

## pack_format
`pack.mcmeta` is set to **46**, the Java resource-pack format for Minecraft 1.21.4, which is the
version targeted by this repository's Paper API dependency. This value describes the **client's**
resource-pack format, not the Paper server version. If you change the supported Minecraft client
version, update the metadata and verify the model/font files against that version's resource-pack
format too.

## Folders
- `assets/grassrpg/textures/item/` — icons & sprites (coins, job badges, GUI widgets, NPC/enemy
  appearances, heraldry). Dimensions vary by category; see spec §3.
- `assets/grassrpg/textures/gui/` — crafting-minigame and shop screen backgrounds. 352×444 PNG.
  See spec §4.
- `assets/grassrpg/font/` — plugin-authored font provider for GUI backgrounds (not art).
- `assets/grassrpg/models/item/` — plugin-authored custom_model_data models (not art).
- `pack.png` — 128×128 pack-list icon (a GrassRPG crest). Generate this too.

## Building
Zip the **contents** of this folder (so `pack.mcmeta` is at the zip root) and apply it, or point the
server's `resource-pack` at a hosted URL. The current PNG set has been imported from the supplied
art ZIP and matches the manifest dimensions. It was cropped from a concept atlas, so inspect sprite
framing and transparent edges; the GUI slot layouts also need to be matched to the final inventories
before shipping. The model and font JSON files are plugin-side integration work described in spec §7.
