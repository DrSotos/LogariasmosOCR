package gr.bill.extraction;

/** Never propagate document contents, model output or HTTP headers to the REST error handler. */
public class ExtractionException extends RuntimeException {
    private final boolean rateLimited;

    public ExtractionException() {
        this(false);
    }

    public ExtractionException(boolean rateLimited) {
        super("Bill extraction unavailable");
        this.rateLimited = rateLimited;
    }

    public boolean rateLimited() {
        return rateLimited;
    }
}
