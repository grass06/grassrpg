package dev.minigame.rpg.dialogue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * A {@link ChatClient} backed by Groq's OpenAI-compatible chat completions API. The request/response
 * (de)serialization is split into static pure methods ({@link #buildRequestBody} /
 * {@link #extractContent}) so they can be unit-tested without the network; {@link #complete} performs
 * the actual HTTP round-trip and must be called off the main server thread.
 */
public final class GroqChatClient implements ChatClient {

    private final DialogueConfig config;
    private final HttpClient http;

    public GroqChatClient(DialogueConfig config) {
        this.config = config;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, config.timeoutSeconds())))
                .build();
    }

    @Override
    public String complete(List<ChatMessage> messages) throws Exception {
        String body = buildRequestBody(config.model(), messages, config.maxTokens(), config.temperature());
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(config.baseUrl().replaceAll("/+$", "") + "/chat/completions"))
                .timeout(Duration.ofSeconds(Math.max(1, config.timeoutSeconds())))
                .header("Authorization", "Bearer " + config.apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("LLM request failed (HTTP " + response.statusCode() + "): "
                    + truncate(response.body()));
        }
        return extractContent(response.body());
    }

    static String buildRequestBody(String model, List<ChatMessage> messages, int maxTokens, double temperature) {
        JsonObject root = new JsonObject();
        root.addProperty("model", model);
        root.addProperty("max_tokens", maxTokens);
        root.addProperty("temperature", temperature);
        JsonArray arr = new JsonArray();
        for (ChatMessage m : messages) {
            JsonObject o = new JsonObject();
            o.addProperty("role", m.role());
            o.addProperty("content", m.content());
            arr.add(o);
        }
        root.add("messages", arr);
        return root.toString();
    }

    static String extractContent(String responseBody) {
        JsonObject root = JsonParser.parseString(responseBody).getAsJsonObject();
        JsonArray choices = root.getAsJsonArray("choices");
        if (choices == null || choices.isEmpty()) {
            throw new IllegalStateException("LLM response had no choices");
        }
        JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
        if (message == null || !message.has("content")) {
            throw new IllegalStateException("LLM response had no message content");
        }
        return stripReasoning(message.get("content").getAsString());
    }

    /**
     * Some models (reasoning variants) prefix the reply with a {@code <think>...</think>} block.
     * Players should never see that, so strip it out, leaving only the spoken reply; a block cut short
     * by the token limit leaves nothing.
     */
    static String stripReasoning(String content) {
        return content.replaceAll("(?s)<think>.*?(</think>|$)", "").trim();
    }

    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }
}
