package gr.bill.model;

import gr.bill.config.ModelConfig;
import jakarta.json.Json;
import jakarta.json.JsonObject;

import java.io.IOException;
import java.net.http.HttpRequest;

/** Responses API accepts PDFs as files and photos as high-detail images. */
final class OpenAiProtocol implements VisionProtocol {
    public void authorize(HttpRequest.Builder request, String key) {
        request.header("Authorization", "Bearer " + key);
    }

    public JsonObject requestBody(String data, String mimeType, String instructions, JsonObject schema) {
        String url = "data:" + mimeType + ";base64," + data;
        var document = "application/pdf".equals(mimeType)
                ? Json.createObjectBuilder().add("type", "input_file").add("filename", "bill.pdf").add("file_data", url)
                : Json.createObjectBuilder().add("type", "input_image").add("detail", "high").add("image_url", url);
        var user = Json.createObjectBuilder().add("role", "user").add("content", Json.createArrayBuilder().add(document));
        var format = Json.createObjectBuilder().add("type", "json_schema").add("name", "bill")
                .add("strict", true).add("schema", schema);
        return Json.createObjectBuilder().add("model", ModelConfig.OPENAI.model).add("store", false)
                .add("instructions", instructions).add("input", Json.createArrayBuilder().add(user))
                .add("text", Json.createObjectBuilder().add("format", format)).add("max_output_tokens", 4096).build();
    }

    public String outputText(JsonObject response) throws IOException {
        if (!"completed".equals(response.getString("status"))) throw new IOException("Incomplete answer");
        String text = null;
        for (var item : response.getJsonArray("output").getValuesAs(JsonObject.class)) {
            if ("reasoning".equals(item.getString("type"))) continue;
            if (!"message".equals(item.getString("type")) || !"completed".equals(item.getString("status"))) {
                throw new IOException("Unexpected output");
            }
            for (var part : item.getJsonArray("content").getValuesAs(JsonObject.class)) {
                if (text != null || !"output_text".equals(part.getString("type"))) throw new IOException("No unique answer");
                text = part.getString("text");
            }
        }
        if (text == null) throw new IOException("Empty answer");
        return text;
    }
}
