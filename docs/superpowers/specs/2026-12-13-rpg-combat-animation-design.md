# GrassRPG — Project 2: Combat, Animation Engine & Adaptive Dummy

*Date: 2026-12-13. Design calls made under the user's "do whatever you like" delegation.*

## Intent & why

Give the RPG its first real moment-to-moment gameplay: fighting. Three pieces, built so the hard
numbers are pure and unit-tested and only the Minecraft wiring is left for in-game feel:

1. **Animation engine** — graduate the spine's NPC slice into real authored-clip-driven rigs with
   procedural blending (speed-scaled playback, look-at, hit reactions). Still display entities, still
   no third-party model plugin.
2. **Combat** — a skill-based but beginner-friendly damage model, a melee combat skill, and the
   hooks to fight entities.
3. **Adaptive combat dummy** — a training entity that tunes its own difficulty to whoever is hitting
   it, so a beginner and an expert both get a fair fight.

## Goals

- Pure, tested combat math: damage from attack level + weapon vs defense, beginner-friendly scaling
  ("somewhat skill-based, not too much").
- Pure, tested adaptive-difficulty controller: smooths recent player performance into a bounded
  difficulty that drives the dummy's health/mitigation/dodge.
- Pure, tested animation sampler: sample an authored clip at a time, interpolating translation,
  rotation (slerp) and scale, with looping — the heart of the engine.
- Runtime: an `AnimatedRig` that maps sampled transforms onto display-entity parts; a combat dummy
  that spawns, shows its health, takes hits, awards melee XP, and adapts.

## Non-goals (project 2)

- PvP balance, weapons/economy integration, mob AI, ranged/magic — later.
- Multi-part humanoid rigs with IK. The engine supports multi-part clips, but the dummy ships as a
  simple rig; richer models come with the resource pack.

## Anti-goals

- Combat so skill-gated that beginners can't win a basic fight.
- A dummy that is either trivial or impossible regardless of the player.

## Decisions

- **Combat skill:** `melee`. Attack scales gently with level (beginner still hits meaningfully).
- **Damage model:** `base = weaponBase * (1 + level * LEVEL_FACTOR)`, mitigated by
  `damage * (100 / (100 + defense))` (diminishing returns, never negative). Crits/variance live in a
  thin RNG layer injected for determinism in tests.
- **Adaptive difficulty:** an exponential moving average over normalized performance samples
  (0 = losing badly, 1 = dominating), clamped to [0,1], starting neutral (0.5). Difficulty maps
  monotonically to a health multiplier, a mitigation fraction and a dodge chance.
- **Animation:** `Keyframe` (time + JOML translation/rotation/scale), `AnimationClip` (sorted
  keyframes, duration, loop), `AnimationSampler` (lerp/slerp/lerp). Runtime `AnimatedRig` drives
  display entities from sampled transforms; procedural drivers adjust playback speed and facing.

## What's left to the builder / later

- Exact tuning constants (LEVEL_FACTOR, EMA alpha, difficulty ranges) — chosen sensibly, tunable.
- Real authored clips and multi-part models arrive with the resource pack.
- In-game feel (hit registration, animation smoothness, dummy fairness) needs a player to confirm.

## Approaches considered

- **Reuse Bukkit entity damage** (make the dummy a real mob): simplest, but fights Minecraft's own
  combat tuning and makes skill-based damage and adaptation awkward. Rejected.
- **Custom combat on a display-entity dummy with an Interaction hitbox (CHOSEN):** full control over
  damage, feedback and adaptation; reuses the spine's NPC path; keeps combat math pure and testable.
