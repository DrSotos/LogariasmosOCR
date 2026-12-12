package gr.bill.extraction;

import gr.bill.dto.Bill;
import gr.bill.model.VisionClient;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonObject;

import java.io.IOException;

@Dependent
public class ExtractionService {
    private final VisionClient client;

    @Inject
    public ExtractionService(VisionClient client) {
        this.client = client;
    }

    public JsonObject usage() {
        return Json.createObjectBuilder().add("aiRequests", client.calls())
                .add("requestsWithUsage", client.measuredCalls()).add("reportedTokens", client.tokens()).build();
    }

    public Bill extract(byte[] data, String mimeType) {
        try {
            String result = client.read(data, mimeType, BillSchema.INSTRUCTIONS, BillSchema.SCHEMA);
            return BillSchema.read(result);
        } catch (VisionClient.RateLimitException limit) {
            throw new ExtractionException(true);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ExtractionException();
        } catch (IOException | RuntimeException failure) {
            // Malformed responses, including JSON parsing errors, can contain sensitive data.
            throw new ExtractionException();
        }
    }
}
