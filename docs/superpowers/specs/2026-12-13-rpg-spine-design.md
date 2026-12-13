# GrassRPG — Core Spine Design

*Working title "GrassRPG"; renameable. Date: 2026-12-13.*

## Intent & why

An open-world, multiplayer RPG for the grass network where the world feels alive: players
earn a living at jobs, build kingdoms, wage war, earn titles and reputation, and talk to NPCs
that have their own lives. The goal is depth and immersion, not a thin minigame. It should be
**skill-based but beginner-friendly** — a newcomer can have fun without mastering systems.

This document covers only the **Core Spine** (project 1 of 5). The spine is the foundation every
later system plugs into. It is deliberately small and fully working end-to-end before we expand.

## Project order (brainstormed, agreed)

1. **Core spine** (this doc): player profiles + persistence, currency/coin-purse, skills/leveling
   framework, one job and one animated NPC end-to-end.
2. Animated NPC + combat + adaptive combat dummy.
3. Economy (inflation, supply/demand) + production jobs with skill-based crafting GUIs.
4. Living NPCs: hybrid dialogue (local parser + LLM), NPC lives (family, friends, rivals),
   reputation & dignity.
5. Guilds/kingdoms (procedural generation in their area), war, titles.

## Decisions (made on the user's "do whatever you like" delegation)

- **Platform:** Paper plugin suite, Java 21, paper-api 1.21.4, `api-version: 1.21` (runs on latest
  releases + ViaVersion), matching the rest of the network.
- **Architecture (Approach B):** multi-module Maven. `rpg-core` exposes the API and domain; feature
  plugins (`rpg-npc`, `rpg-combat`, `rpg-economy`, …) depend on it. Persistence sits behind
  repository interfaces: SQLite for local dev, swap to MySQL + Redis for the network with no
  feature-code changes.
- **Currency:** stored as a single `long` in **copper base units**. Denominations and ratios:
  copper = 1; silver = 100 copper; gold = 10,000 copper (100 silver); platinum = 1,000,000 copper
  (100 gold). Anchors from the brief: ~5 copper ≈ one loaf of bread; one gold ≈ an average
  household's yearly income. No floating point anywhere in money math; overflow is checked.
- **Animation:** our own display-entity animation engine (procedural rig + authored clips), no
  third-party model plugin. (Built in project 2; the spine only needs one NPC to prove the path.)
- **NPC dialogue:** hybrid — local intent parser for known interactions, LLM for open-ended chat,
  behind a provider interface with a key the user controls. (Project 4; spine stubs the interface.)

## Goals

- A player profile that loads on join, saves on quit and periodically, behind a storage interface.
- A correct, exact currency system with a coin purse: deposit, withdraw, afford-checks, formatting
  ("1g 20s 5c"), parsing, and a greedy coin breakdown.
- A skills/leveling framework: named skills, XP, levels, a configurable XP curve, level-up events.
- One production job (baker) and one animated NPC wired through the above, proving the vertical.
- Everything network-shaped: no assumption of a single server or single-threaded economy.

## Non-goals (for the spine)

- The real economy (inflation, markets), combat, kingdoms, war, titles, reputation, NPC lives,
  and the full dialogue system — these are later projects. The spine only lays their foundation.
- The production animation engine and the resource pack (the user will hand the pack to ChatGPT
  for image generation once the systems are otherwise finished).

## Anti-goals

- Floating-point money, or any design that can desync balances across servers.
- Chat-menu NPC interaction ("click option 1"). Dialogue must be typed/spoken, even later.
- Deep systems that lock out beginners.

## Constraints

- Local-first development, but architected for many concurrent players on the network.
- Must coexist with ViaVersion so modern clients can connect.
- Money and shared economy state must be concurrency-safe.

## Spine components & boundaries

- `economy`: `Denomination`, `Money` (immutable, long copper, checked arithmetic), `Purse`
  (synchronized balance), `InsufficientFundsException`. Pure domain, no Bukkit — fully unit-tested.
- `profile`: `PlayerProfile` (uuid, purse, skills, metadata), `ProfileRepository` interface, an
  in-memory impl for tests and a SQLite impl for runtime; a `ProfileService` that caches loaded
  profiles and handles join/quit/autosave.
- `skill`: `SkillType`, `SkillProgress` (xp, level), an XP curve function, `SkillService` emitting
  level-up events.
- `plugin`: the `RpgCorePlugin` bootstrap wiring services to Bukkit lifecycle, plus a minimal
  `/rpg` command (balance, pay, skills) to exercise the spine in-game.

## What's left to the builder

- Exact XP curve shape (will pick a gentle polynomial; beginner-friendly early levels).
- SQLite schema details and connection pooling choice.
- The `/rpg` command surface beyond balance/pay/skills.

## Approaches considered

- **A — Single plugin, YAML-per-player.** Simplest, but no shared state across servers and unsafe
  for a global economy; would be rewritten at network time. Rejected (conflicts with network goal).
- **B — Modular plugins + repository-abstracted storage (SQLite→MySQL/Redis). CHOSEN.** Matches
  "local now, design for network"; lets the economy go multiplayer without touching feature code.
- **C — Modular plugins + full MySQL/Redis from day one.** Same structure, heavier infra now for no
  near-term gain given local-first development. Deferred; B reaches the same place later.
