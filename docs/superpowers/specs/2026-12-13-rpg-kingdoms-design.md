# GrassRPG — Project 5: Guilds/Kingdoms, War & Titles

*Date: 2026-12-13. Design calls under the user's standing "do whatever you like" delegation.*

## Intent & why

Let players found kingdoms, claim land, earn titles, and go to war — the social/territorial layer
that turns the world from a sandbox into a place with sides. Chosen to build now because, unlike
project 3's crafting GUIs (resource pack) and project 4's dialogue (LLM key), all of this is pure
logic plus ordinary block placement — buildable and testable without anything from the user.

## Goals (logic core, this increment)

- **Kingdoms:** found a kingdom (unique name), members with ranks (founder/officer/member), a
  treasury, one kingdom per player.
- **Claims:** a kingdom claims chunks; no two kingdoms can own the same chunk; query ownership.
- **Titles:** award titles to players; unique titles (e.g. **"First King"**, to the founder of the
  very first kingdom) can only ever be held by one person.
- **War:** a state machine between two kingdoms — declare → active → ended (with an outcome) — with
  the obvious guards (no self-war, no duplicate active war).

## Non-goals (this increment)

- The procedural kingdom *build* in the world (layout/structure generation) and the runtime commands
  come next; this increment is the rules they rest on.
- Reputation/dignity (that's project 4).
- War *mechanics* (objectives, raiding, scoring) beyond the state machine — later.

## Anti-goals

- Overlapping claims or a "First King" that two people can hold.
- A player silently belonging to two kingdoms.

## Decisions

- **Claims are chunk-based** (world + chunk x/z) — matches Minecraft and keeps the math simple.
- **One kingdom per player**, tracked centrally; the founder can't just leave (must disband or hand
  off) so a kingdom always has an owner.
- **Kingdom look/customization** ("lots of options", procedurally generated inside its area): modeled
  later as a generation spec seeded per kingdom; the claim area defined here bounds it.
- **Titles** live in their own service so combat/economy/kingdoms can all grant them; uniqueness is
  enforced centrally.

## What's left to the builder / later

- Procedural kingdom generation in the claimed area; runtime commands (`/kingdom …`, `/war …`),
  persistence of kingdoms/claims/titles/wars (reuse the repository pattern), and war mechanics.
- Tuning: claim limits, treasury costs to found/claim, officer permissions.

## Approaches considered

- **Region/polygon claims:** flexible borders but fiddly overlap math and UX. Rejected for now in
  favor of chunk claims (standard, cheap, griefing-resistant); polygon borders can wrap chunks later.
- **Kingdoms as a thin wrapper over a permissions plugin:** ties the RPG to external software and its
  model. Rejected — own the model, like the rest of GrassRPG.
