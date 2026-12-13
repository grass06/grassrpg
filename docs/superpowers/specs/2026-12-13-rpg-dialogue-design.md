# GrassRPG — Project 4 (part 1): Living NPC dialogue

*Date: 2026-12-13. Design under the user's standing "do whatever you like" delegation. The user
chose **Hybrid** dialogue earlier and supplied a **Groq** free API key for testing.*

## Intent & why

NPCs should feel alive: you walk up, you *type* to them in plain language, and they answer in
character — not a numbered chat menu. This is the dialogue half of project 4; NPC lives
(families, routines) and reputation/dignity come after.

## Decisions

- **Hybrid, LLM-first with a local fallback.** A cheap local parser answers the trivial, high-volume
  intents instantly and offline (greetings, farewells, "who are you"). Everything else goes to the
  LLM so replies are open-ended. If the LLM is disabled or errors (no key, rate-limited, network),
  we fall back to the local parser, then to a generic in-character line — so an NPC *always* answers
  and the game never hangs on the network.
- **Provider-agnostic client.** `ChatClient` is an interface; `GroqChatClient` talks to Groq's
  OpenAI-compatible endpoint (`/openai/v1/chat/completions`). Swapping to Gemini/OpenRouter/local
  Ollama later is a new `ChatClient` + a config change, nothing else.
- **Config-driven, key never in the repo.** Provider base URL, model, api key, token cap,
  temperature and timeout come from `config.yml` in the server's plugin data folder (git-ignored),
  overridable by the `GRASSRPG_LLM_KEY` env var. Default model: `llama-3.1-8b-instant` (fast, good
  enough for banter; configurable).
- **Persona as a system prompt.** Each NPC has an `NpcPersona` (name, role, personality, world
  context) compiled into a short system prompt that pins tone and forbids breaking character or
  dumping lore walls. Replies are length-capped.
- **Bounded memory.** A per-player `ConversationHistory` keeps only the last few turns, so prompts
  stay small (cost/latency) and an NPC remembers the current conversation but not forever.

## Scope — this increment (logic core + live-verified client)

- `dialogue` package: `ChatMessage`, `NpcPersona`, `PromptBuilder`, `LocalDialogueParser`,
  `ConversationHistory`, `ChatClient` + `GroqChatClient`, `DialogueConfig`, `DialogueService`.
- Pure pieces are TDD'd (prompt building, parser intents, history bounding, Groq request/response
  (de)serialization, service routing/fallback with a fake client). The real HTTP call is verified by
  one live Groq round-trip, not a unit test.

## Non-goals (later increments)

- Runtime wiring: right-click an NPC to enter "conversation mode", a chat listener that routes the
  player's typed lines to the NPC and shows the reply, exiting on walk-away/"bye". (Next.)
- NPC lives (families, jobs, routines), reputation and dignity.
- Streaming replies, tool/function calling, letting NPCs take world actions from chat.

## Anti-goals

- Blocking the main thread on the network (all LLM calls run async).
- Shipping the API key in the jar or git.
- An NPC that goes silent because the API failed.
