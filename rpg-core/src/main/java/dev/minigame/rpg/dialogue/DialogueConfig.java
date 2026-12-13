package dev.minigame.rpg.dialogue;

/**
 * LLM dialogue settings, loaded from the plugin's config.yml (with the api key also overridable by
 * the {@code GRASSRPG_LLM_KEY} environment variable). When {@link #enabled()} is false or the key is
 * blank, the dialogue service runs local-only (no network).
 *
 * @param enabled     master switch for the LLM path
 * @param baseUrl     provider base URL, e.g. https://api.groq.com/openai/v1
 * @param model       model id, e.g. llama-3.1-8b-instant
 * @param apiKey      bearer token (never logged, never committed)
 * @param maxTokens   cap on the reply length
 * @param temperature sampling temperature
 * @param timeoutSeconds per-request timeout
 */
public record DialogueConfig(boolean enabled, String baseUrl, String model, String apiKey,
                             int maxTokens, double temperature, int timeoutSeconds) {

    public boolean usable() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }
}
