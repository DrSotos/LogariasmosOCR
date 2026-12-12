package gr.bill.api;

import jakarta.json.Json;
import jakarta.ws.rs.core.Response;

/** Never include the submitted values or an upstream exception in a user message. */
final class Responses {
    private Responses() {}

    static Response message(int status, String text) {
        return Response.status(status)
                .entity(Json.createObjectBuilder().add("message", text).build())
                .build();
    }
}
