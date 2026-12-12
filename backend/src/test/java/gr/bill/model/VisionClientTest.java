package gr.bill.model;

import com.sun.net.httpserver.HttpServer;
import gr.bill.config.ModelConfig;
import gr.bill.upload.FileValidator;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.Map;
import gr.bill.extraction.ExtractionException;
import gr.bill.extraction.ExtractionService;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class VisionClientTest {
    private HttpServer server;
    private VisionClient client;
    private ExtractionService service;
    private volatile JsonObject request;
    private volatile com.sun.net.httpserver.Headers headers;

    @BeforeEach
    void setUp() throws IOException {
        // Exercise the HTTP boundary without a real key, uploaded document or paid request.
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    }

    private void select(ModelConfig provider) {
        client = new VisionClient(provider, URI.create("http://127.0.0.1:" + server.getAddress().getPort()), "test");
        service = new ExtractionService(client);
    }

    @AfterEach
    void tearDown() {
        if (client != null) client.close();
        server.stop(0);
    }

    private void respond(int status, String body) {
        server.createContext("/", exchange -> {
            try (exchange; var reader = Json.createReader(exchange.getRequestBody())) {
                headers = exchange.getRequestHeaders();
                request = reader.readObject();
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/pdf", "image/png", "image/jpeg"})
    void inlineDocumentWithStrictSchema(String mime) {
        select(ModelConfig.GEMINI);
        String bill = """
                {"full_name":"Άννα","street_address":null,"city_or_area":null,
                 "postal_code":null,"supply_number":"001234567"}
                """;
        respond(200, """
                {"candidates":[{"finishReason":"STOP","content":{"parts":[
                    {"thought":true,"text":"ignore"},{"text":%s}]}}]}
                """.formatted(Json.createValue(bill)));

        var result = service.extract(new byte[] {1, 2, 3}, mime);
        assertEquals("Άννα", result.full_name());
        assertNull(result.street_address());
        assertEquals("001234567", result.supply_number());
        assertEquals("test", headers.getFirst("x-goog-api-key"));
        assertFalse(request.getJsonObject("systemInstruction").getJsonArray("parts").isEmpty());
        var config = request.getJsonObject("generationConfig");
        assertEquals("application/json", config.getString("responseMimeType"));
        var schema = config.getJsonObject("responseJsonSchema");
        assertFalse(schema.getBoolean("additionalProperties"));
        assertEquals(5, schema.getJsonArray("required").size());
        var file = request.getJsonArray("contents").getJsonObject(0)
                .getJsonArray("parts").getJsonObject(0).getJsonObject("inlineData");
        assertEquals(mime, file.getString("mimeType"));
        assertEquals("AQID", file.getString("data"));
    }

    private static final String BILL = """
            {"full_name":"Test","street_address":null,"city_or_area":null,
             "postal_code":null,"supply_number":"001234567"}
            """;

    @ParameterizedTest
    @EnumSource(ModelConfig.class)
    void everyUploadSendsTheEntireReadablePdf(ModelConfig provider) throws Exception {
        select(provider);
        byte[] pdf = BillFixture.multipagePdf();
        String mime = FileValidator.detect(pdf);
        assertEquals(0, service.usage().getInt("aiRequests"));
        String output = Json.createValue(BILL).toString();
        respond(200, switch (provider) {
            case GEMINI -> """
                    {"usageMetadata":{"totalTokenCount":81},"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":%s}]}}]}
                    """.formatted(output);
            case ANTHROPIC -> """
                    {"stop_reason":"end_turn","content":[{"type":"text","text":%s}]}
                    """.formatted(output);
            case OPENAI -> """
                    {"status":"completed","output":[{"type":"message","status":"completed",
                    "content":[{"type":"output_text","text":%s}]}]}
                    """.formatted(output);
        });
        for (int attempt = 1; attempt <= 2; attempt++) {
            request = null;
            assertEquals("Test", service.extract(pdf, mime).full_name());
            assertEquals(attempt, service.usage().getInt("aiRequests"));
            String encoded = switch (provider) {
                case GEMINI -> request.getJsonArray("contents").getJsonObject(0).getJsonArray("parts")
                        .getJsonObject(0).getJsonObject("inlineData").getString("data");
                case OPENAI -> request.getJsonArray("input").getJsonObject(0).getJsonArray("content")
                        .getJsonObject(0).getString("file_data").split(",", 2)[1];
                case ANTHROPIC -> request.getJsonArray("messages").getJsonObject(0).getJsonArray("content")
                        .getJsonObject(0).getJsonObject("source").getString("data");
            };
            assertArrayEquals(pdf, Base64.getDecoder().decode(encoded));
        }
        assertEquals(provider == ModelConfig.GEMINI ? 162 : 0, service.usage().getInt("reportedTokens"));
        assertEquals(provider == ModelConfig.GEMINI ? 2 : 0, service.usage().getInt("requestsWithUsage"));
    }

    @Test
    void reportsOnlyMeasuredUsage() {
        assertEquals(-1, VisionClient.usage(JsonObject.EMPTY_JSON_OBJECT));
        assertEquals(123, VisionClient.usage(Json.createObjectBuilder().add("usageMetadata",
                Json.createObjectBuilder().add("totalTokenCount", 123)).build()));
        assertEquals(105, VisionClient.usage(Json.createObjectBuilder().add("usage",
                Json.createObjectBuilder().add("total_tokens", 105)).build()));
        assertEquals(111, VisionClient.usage(Json.createObjectBuilder().add("usage",
                Json.createObjectBuilder().add("input_tokens", 100).add("output_tokens", 9)
                        .add("cache_read_input_tokens", 2)).build()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/pdf", "image/png", "image/jpeg"})
    void responsesApi(String mime) {
        select(ModelConfig.OPENAI);
        respond(200, """
                {"status":"completed","output":[{"type":"reasoning"},{"type":"message","status":"completed",
                  "content":[{"type":"output_text","text":%s}]}]}
                """.formatted(Json.createValue(BILL)));
        assertEquals("001234567", service.extract(new byte[]{1,2,3}, mime).supply_number());
        assertEquals("Bearer test", headers.getFirst("Authorization"));
        assertNull(headers.getFirst("x-goog-api-key"));
        assertFalse(request.getBoolean("store"));
        var file = request.getJsonArray("input").getJsonObject(0).getJsonArray("content").getJsonObject(0);
        boolean pdf = mime.equals("application/pdf");
        assertEquals(pdf ? "input_file" : "input_image", file.getString("type"));
        assertEquals("data:" + mime + ";base64,AQID", file.getString(pdf ? "file_data" : "image_url"));
        var format = request.getJsonObject("text").getJsonObject("format");
        assertTrue(format.getBoolean("strict"));
        assertEquals(5, format.getJsonObject("schema").getJsonArray("required").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/pdf", "image/png", "image/jpeg"})
    void messagesApi(String mime) {
        select(ModelConfig.ANTHROPIC);
        respond(200, """
                {"stop_reason":"end_turn","content":[{"type":"text","text":%s}]}
                """.formatted(Json.createValue(BILL)));
        assertEquals("001234567", service.extract(new byte[]{1,2,3}, mime).supply_number());
        assertEquals("test", headers.getFirst("x-api-key"));
        assertEquals("2023-06-01", headers.getFirst("anthropic-version"));
        assertNull(headers.getFirst("Authorization"));
        var block = request.getJsonArray("messages").getJsonObject(0).getJsonArray("content").getJsonObject(0);
        assertEquals(mime.equals("application/pdf") ? "document" : "image", block.getString("type"));
        assertEquals(mime, block.getJsonObject("source").getString("media_type"));
        assertEquals("AQID", block.getJsonObject("source").getString("data"));
        var format = request.getJsonObject("output_config").getJsonObject("format");
        assertEquals(5, format.getJsonObject("schema").getJsonArray("required").size());
    }

    @ParameterizedTest
    @EnumSource(ModelConfig.class)
    void refusesIncompleteAnswers(ModelConfig provider) {
        select(provider);
        respond(200, switch (provider) {
            case OPENAI -> "{\"status\":\"incomplete\"}";
            case ANTHROPIC -> "{\"stop_reason\":\"max_tokens\",\"content\":[]}";
            case GEMINI -> "{\"candidates\":[]}";
        });
        assertThrows(ExtractionException.class, () -> service.extract(new byte[]{1}, "image/png"));
    }

    @Test
    void neverReuseCredentialsAcrossProviders() {
        var legacy = Map.of("GEMINI_API_KEY", "example");
        assertEquals("example", ModelConfig.GEMINI.apiKey(legacy));
        assertTrue(ModelConfig.OPENAI.apiKey(legacy).isEmpty());
        assertTrue(ModelConfig.ANTHROPIC.apiKey(legacy).isEmpty());
        assertTrue(ModelConfig.GEMINI.apiKey(Map.of("AI_API_KEY", "sk-test")).isEmpty());
        assertTrue(ModelConfig.OPENAI.apiKey(Map.of("AI_API_KEY", "sk-ant-test")).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "429", "sensitive non-JSON", "{}", "{\"candidates\":[]}",
            """
            {"candidates":[{"finishReason":"SAFETY","content":{"parts":[{"text":"sensitive"}]}}]}
            """,
            """
            {"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":"{}"}]}}]}
            """
    })
    void errorsContainNoResponseData(String body) {
        select(ModelConfig.GEMINI);
        respond(body.equals("429") ? 429 : 200, body);
        var failure = assertThrows(ExtractionException.class, () -> service.extract(new byte[1], "image/png"));
        assertEquals(body.equals("429"), failure.rateLimited());
        assertNull(failure.getCause());
        assertEquals("Bill extraction unavailable", failure.getMessage());
    }
}
