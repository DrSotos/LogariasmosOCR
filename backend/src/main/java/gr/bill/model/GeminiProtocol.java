package gr.bill.model;

import jakarta.json.Json;
import jakarta.json.JsonObject;

import java.io.IOException;
import java.net.http.HttpRequest;

final class GeminiProtocol implements VisionProtocol {
    public void authorize(HttpRequest.Builder request, String key) {
        request.header("x-goog-api-key", key);
    }

    public JsonObject requestBody(String data, String mimeType, String instructions, JsonObject schema) {
        // Send the whole document inline without creating a Files API object.
        var inline = Json.createObjectBuilder().add("mimeType", mimeType)
                .add("data", data);
        var user = Json.createObjectBuilder().add("role", "user").add("parts", Json.createArrayBuilder()
                .add(Json.createObjectBuilder().add("inlineData", inline))
                .add(Json.createObjectBuilder().add("text", "Extract the billed supply details.")));
        var system = Json.createObjectBuilder().add("parts", Json.createArrayBuilder()
                .add(Json.createObjectBuilder().add("text", instructions)));
        var config = Json.createObjectBuilder().add("responseMimeType", "application/json")
                .add("responseJsonSchema", schema).add("maxOutputTokens", 4096);
        return Json.createObjectBuilder().add("systemInstruction", system)
                .add("contents", Json.createArrayBuilder().add(user))
                .add("generationConfig", config).build();
    }

    public String outputText(JsonObject response) throws IOException {
        var candidates = response.getJsonArray("candidates");
        if (candidates == null || candidates.size() != 1) throw new IOException("No unique answer");
        var answer = candidates.getJsonObject(0);
        if (!"STOP".equals(answer.getString("finishReason", ""))) throw new IOException("Incomplete answer");
        var text = new StringBuilder();
        for (var part : answer.getJsonObject("content").getJsonArray("parts").getValuesAs(JsonObject.class)) {
            if (!part.getBoolean("thought", false)) text.append(part.getString("text"));
        }
        if (text.isEmpty()) throw new IOException("Empty answer");
        return text.toString();
    }
}
