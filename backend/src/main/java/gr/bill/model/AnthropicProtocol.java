package gr.bill.model;

import gr.bill.config.ModelConfig;
import jakarta.json.Json;
import jakarta.json.JsonObject;

import java.io.IOException;
import java.net.http.HttpRequest;

/** Messages API uses a base64 source and a different block type for PDFs. */
final class AnthropicProtocol implements VisionProtocol {
    public void authorize(HttpRequest.Builder request, String key) {
        request.header("x-api-key", key).header("anthropic-version", "2023-06-01");
    }

    public JsonObject requestBody(String data, String mimeType, String instructions, JsonObject schema) {
        var source = Json.createObjectBuilder().add("type", "base64").add("media_type", mimeType).add("data", data);
        var document = Json.createObjectBuilder().add("type", "application/pdf".equals(mimeType) ? "document" : "image")
                .add("source", source);
        var content = Json.createArrayBuilder().add(document)
                .add(Json.createObjectBuilder().add("type", "text").add("text", "Extract the billed supply details."));
        var user = Json.createObjectBuilder().add("role", "user").add("content", content);
        var format = Json.createObjectBuilder().add("type", "json_schema").add("schema", schema);
        return Json.createObjectBuilder().add("model", ModelConfig.ANTHROPIC.model).add("max_tokens", 4096)
                .add("system", instructions).add("messages", Json.createArrayBuilder().add(user))
                .add("output_config", Json.createObjectBuilder().add("format", format)).build();
    }

    public String outputText(JsonObject response) throws IOException {
        var parts = response.getJsonArray("content");
        if (!"end_turn".equals(response.getString("stop_reason")) || parts.size() != 1
                || !"text".equals(parts.getJsonObject(0).getString("type"))) {
            throw new IOException("Incomplete or ambiguous answer");
        }
        return parts.getJsonObject(0).getString("text");
    }
}
