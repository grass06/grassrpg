# GrassRPG — Project 4 (part 2): NPC lives, reputation & dignity

*Date: 2026-12-13. Design under the user's standing "do whatever you like" delegation.*

## Intent & why

NPCs should feel like they have lives, not just lines: families (spouses, children, parents,
siblings), friends and rivals, and a daily routine (sleep, work, eat, socialize). And the world
should react to *you*: **reputation** (how a faction regards you) and **dignity** (how you carry
yourself — your personal honor). Both feed dialogue and, later, prices and access.

This completes project 4; the dialogue engine (part 1) is already in.

## Scope — logic cores (TDD), then wiring

**NPC lives (`life` package)**
- `NpcIdentity` — id, name, role, age.
- `RelationType` — SPOUSE, PARENT, CHILD, SIBLING, FRIEND, RIVAL. Linking one direction creates the
  correct counterpart automatically (SPOUSE↔SPOUSE, PARENT→CHILD inverse, SIBLING/FRIEND/RIVAL
  symmetric). A `RelationshipGraph` stores them with queries (spouse, children, parents, friends,
  rivals, "how is A related to B").
- `DailyRoutine` — time blocks over a 24-hour day mapping an hour to an `Activity` (SLEEP, WORK,
  EAT, SOCIALIZE, HOME, WANDER) and a place; `activityAt(hour)`. `Routines` builds sensible defaults
  (e.g. a villager). Minecraft daytime ticks convert to an hour at the runtime edge.

**Reputation & dignity (`reputation` package)**
- `ReputationTier` — HATED, HOSTILE, NEUTRAL, LIKED, TRUSTED, REVERED, with score thresholds.
- `ReputationService` — per-player standing with a faction (keyed by faction id; kingdoms are the
  obvious factions), clamped score, `adjust`, `tier`. In memory for now.
- `Dignity` — a player's personal honor as a value object with `DignityTier`
  (DISGRACED, COMMON, RESPECTED, HONORED, NOBLE). Lives on `PlayerProfile` and is **persisted**
  (new `dignity` column, with a safe ALTER-if-missing migration).

**Wiring**
- `PersonaFactory` compiles an `NpcIdentity` + its relationships + current routine activity + the
  talking player's reputation and dignity into the `NpcPersona` context, so the LLM naturally knows
  the NPC's family and how warmly to treat the player. Talking NPCs can be spawned with a small
  generated family.
- `/rpg` shows dignity; `/rpg rep` shows standings.

## Non-goals (later)

- Persisting reputation and the NPC social graph — folded into project 5's persistence pass.
- NPCs physically walking their routine in the world (pathfinding), procreation/aging over time,
  reputation effects on prices/quests. The data and hooks land now; the sim comes later.

## Anti-goals

- One-directional relationships that disagree (A married to B but B single).
- Unbounded reputation/dignity scores.
- Dignity silently lost on relog (hence: persist it now).
