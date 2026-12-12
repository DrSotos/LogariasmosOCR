package gr.bill.api;

import gr.bill.config.ModelConfig;
import gr.bill.extraction.ExtractionException;
import jakarta.json.Json;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import gr.bill.extraction.ExtractionService;
import gr.bill.upload.FileValidator;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.io.IOException;
import java.io.InputStream;

@Path("/extract")
@RequestScoped
@Consumes(MediaType.APPLICATION_OCTET_STREAM)
@Produces(MediaType.APPLICATION_JSON)
public class ExtractionResource {
    private static final int MAX_BYTES = 10 * 1024 * 1024;

    @Inject ExtractionService extraction;

    // Show the destination before upload without exposing the credential or its value.
    @GET
    public Response settings() {
        var provider = ModelConfig.selected();
        return Response.ok(Json.createObjectBuilder().add("provider", provider.label)
                .add("configured", !provider.apiKey(System.getenv()).isBlank()).build())
                .header("Cache-Control", "no-store").build();
    }

    @GET
    @Path("/usage")
    public Response usage() {
        return Response.ok(extraction.usage()).header("Cache-Control", "no-store").build();
    }

    @POST
    public Response extract(InputStream body, @HeaderParam("X-Expected-Provider") String expected) {
        // Never forward a bill if the browser showed a different destination before upload.
        if (expected != null && !ModelConfig.selected().label.equals(expected)) {
            return Responses.message(409, "Η υπηρεσία ανάγνωσης άλλαξε. Ανανεώστε τη σελίδα και ελέγξτε τον πάροχο.");
        }
        // A raw bounded stream avoids multipart spooling, even without Content-Length.
        byte[] data;
        String mimeType;
        try {
            data = body.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) {
                return Responses.message(413, "Το αρχείο υπερβαίνει τα 10 MiB.");
            }
            mimeType = FileValidator.detect(data);
        } catch (IOException invalid) {
            return Responses.message(400,
                    "Επιλέξτε έγκυρο PDF χωρίς κωδικό έως 30 σελίδες ή εικόνα JPG/PNG έως 50 MP.");
        }
        try {
            return Response.ok(extraction.extract(data, mimeType))
                    .header("Cache-Control", "no-store").build();
        } catch (ExtractionException unavailable) {
            if (unavailable.rateLimited()) {
                return Responses.message(429, "Συμπληρώθηκε το όριο χρήσης της υπηρεσίας AI. Δοκιμάστε αργότερα.");
            }
            return Responses.message(502,
                    "Η αυτόματη ανάγνωση απέτυχε. Δοκιμάστε ξανά ή συμπληρώστε τα στοιχεία σας.");
        }
    }
}
