package gr.bill.api;

import gr.bill.dto.Bill;
import gr.bill.dto.BillJson;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.validation.Validator;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Path("/submit")
@RequestScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class SubmissionResource {
    // Includes room for escaped Unicode in each of the five fields.
    private static final int MAX_BYTES = 8192;

    @Inject Validator validator;

    @POST
    public Response submit(InputStream body) {
        Bill reviewed;
        try {
            byte[] data = body.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) {
                return Responses.message(413, "Η φόρμα υπερβαίνει το επιτρεπόμενο μέγεθος.");
            }
            reviewed = BillJson.parse(new String(data, StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException invalid) {
            return Responses.message(400, "Η μορφή της φόρμας δεν είναι έγκυρη.");
        }
        if (!validator.validate(reviewed).isEmpty()) {
            return Responses.message(400, "Ελέγξτε τα πέντε πεδία και δοκιμάστε ξανά.");
        }
        return Responses.message(200, "Τα στοιχεία υποβλήθηκαν επιτυχώς.");
    }
}
