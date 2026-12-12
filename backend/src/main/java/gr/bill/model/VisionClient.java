package gr.bill.model;

import gr.bill.config.ModelConfig;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;
import jakarta.json.JsonObject;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.atomic.LongAdder;

/** Owns HTTP lifecycle, error handling and selection of exactly one API per deployment. */
@ApplicationScoped
public class VisionClient {
    private final LongAdder calls = new LongAdder();
    private final LongAdder tokens = new LongAdder();
    private final LongAdder measuredCalls = new LongAdder();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final URI endpoint;
    private final String key;
    private final VisionProtocol protocol;

    public VisionClient() {
        this(ModelConfig.selected());
    }

    private VisionClient(ModelConfig provider) {
        this(provider, provider.endpoint, provider.apiKey(System.getenv()));
    }

    // Package-private so tests can use a loopback server without real credentials.
    VisionClient(ModelConfig provider, URI endpoint, String key) {
        this.endpoint = endpoint;
        this.key = key;
        this.protocol = switch (provider) {
            case GEMINI -> new GeminiProtocol();
            case OPENAI -> new OpenAiProtocol();
            case ANTHROPIC -> new AnthropicProtocol();
        };
    }

    public String read(byte[] data, String mimeType, String instructions, JsonObject schema)
            throws IOException, InterruptedException {
        if (key.isBlank()) throw new IOException("Missing model credential");
        var builder = HttpRequest.newBuilder(endpoint).timeout(ModelConfig.REQUEST_TIMEOUT)
                .header("Content-Type", "application/json");
        protocol.authorize(builder, key);
        var body = protocol.requestBody(Base64.getEncoder().encodeToString(data), mimeType, instructions, schema);
        var request = builder.POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        calls.increment();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 429) throw new RateLimitException();
        if (response.statusCode() != 200) throw new IOException("Model request failed");

        try (var reader = Json.createReader(new StringReader(response.body()))) {
            var answer = reader.readObject();
            int used = usage(answer);
            if (used >= 0) {
                tokens.add(used);
                measuredCalls.increment();
            }
            return protocol.outputText(answer);
        }
    }

    public long calls() { return calls.sum(); }
    public long measuredCalls() { return measuredCalls.sum(); }
    public long tokens() { return tokens.sum(); }

    static int usage(JsonObject answer) {
        if (answer.get("usageMetadata") instanceof JsonObject meta) return meta.getInt("totalTokenCount", -1);
        if (!(answer.get("usage") instanceof JsonObject usage)) return -1;
        if (usage.containsKey("total_tokens")) return usage.getInt("total_tokens", -1);
        int in = usage.getInt("input_tokens", -1), out = usage.getInt("output_tokens", -1);
        return in < 0 || out < 0 ? -1 : in + out + usage.getInt("cache_read_input_tokens", 0)
                + usage.getInt("cache_creation_input_tokens", 0);
    }

    public static final class RateLimitException extends IOException {}

    @PreDestroy
    void close() {
        http.close();
    }
}
