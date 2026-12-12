package gr.bill.dto;

import jakarta.json.bind.JsonbBuilder;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BillTest {
    // The test JVM has no application server providing an expression language engine.
    private static final ValidatorFactory FACTORY = Validation.byDefaultProvider()
            .configure().messageInterpolator(new ParameterMessageInterpolator())
            .buildValidatorFactory();
    private final Validator validator = FACTORY.getValidator();

    @AfterAll
    static void closeFactory() {
        FACTORY.close();
    }

    @Test
    void serializesAllKeysEvenWhenMissing() throws Exception {
        var partial = new Bill(null, null, null, null, "0012345678");
        try (var jsonb = JsonbBuilder.create()) {
            assertEquals(partial, BillJson.parse(jsonb.toJson(partial)));
        }
    }

    @Test
    void acceptsFormattedIdentifiersWithoutChangingDigits() {
        var bill = new Bill("Δοκιμή", "Οδός 1", "123 45", "Πόλη", "0 01234567-8");
        assertTrue(validator.validate(bill).isEmpty());
        assertEquals("0 01234567-8", bill.supply_number());
    }

    @Test
    void rejectsIncompleteOrMalformedSubmissions() {
        var bill = new Bill(" ", null, "1234", "A".repeat(151), "1A12345678");
        assertEquals(5, validator.validate(bill).size());
        var blank = new Bill(null, null, null, null, null);
        assertEquals(5, validator.validate(blank).size());
    }
}
