package gr.bill.model;

import jakarta.json.JsonObject;
import java.io.IOException;
import java.net.http.HttpRequest;

/** Only wire formats vary. The extraction instructions and schema always come from BillSchema. */
interface VisionProtocol {
    void authorize(HttpRequest.Builder request, String key);
    JsonObject requestBody(String data, String mimeType, String instructions, JsonObject schema);
    String outputText(JsonObject response) throws IOException;
}
