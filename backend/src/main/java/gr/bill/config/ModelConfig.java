package gr.bill.config;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;

/** Fixed destinations prevent a browser request or an arbitrary model URL from routing a bill. */
public enum ModelConfig {
    GEMINI("Google Gemini", "gemini-3.5-flash-lite",
            "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"),
    OPENAI("OpenAI", "gpt-5.4-mini-2026-03-17", "https://api.openai.com/v1/responses"),
    ANTHROPIC("Anthropic Claude", "claude-haiku-4-5-20251001", "https://api.anthropic.com/v1/messages");

    public static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(90);
    public final String label;
    public final String model;
    public final URI endpoint;

    ModelConfig(String label, String model, String endpoint) {
        this.label = label;
        this.model = model;
        this.endpoint = URI.create(endpoint.replace("{model}", model));
    }

    public static ModelConfig selected() {
        return valueOf(System.getenv().getOrDefault("AI_PROVIDER", "gemini").strip().toUpperCase(Locale.ROOT));
    }

    public String apiKey(Map<String, String> env) {
        // A legacy Gemini key is never used for another service. Reject obvious key mix-ups.
        String key = env.getOrDefault("AI_API_KEY", env.getOrDefault(name() + "_API_KEY", "")).strip();
        if (key.isEmpty() || key.equals("replace_with_your_api_key")) return "";
        if (key.startsWith("sk-ant-")) return this == ANTHROPIC ? key : "";
        if (key.startsWith("sk-")) return this == OPENAI ? key : "";
        if (key.startsWith("AIza") || key.startsWith("AQ.")) return this == GEMINI ? key : "";
        return key;
    }
}
