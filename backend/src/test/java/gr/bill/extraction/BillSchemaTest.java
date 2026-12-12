package gr.bill.extraction;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class BillSchemaTest {
    // All examples are synthetic. Names must pass through independently of language or script.
    private static final String JSON = """
            {"postal_code":"123 45","street_address":null,"city_or_area":"  ",
             "supply_number":"001-2345678","full_name":"NAME"}
            """;

    @ParameterizedTest
    @ValueSource(strings = {"Ανθή Ράλλη", "Alex García", "李明", "نور علي"})
    void preservesSpellingAndSupplyDigits(String name) {
        var bill = BillSchema.read(JSON.replace("NAME", name));
        assertEquals(name, bill.full_name());
        assertEquals("001-2345678", bill.supply_number());
        assertEquals("123 45", bill.postal_code());
        assertNull(bill.street_address());
        assertNull(bill.city_or_area());
    }

    @Test
    void leavesOnlyInvalidValuesBlank() {
        var bill = BillSchema.read(JSON.replace("123 45", "123").replace("001-2345678", "00?-2345678"));
        assertNull(bill.supply_number());
        assertNull(bill.postal_code());
        assertEquals("NAME", bill.full_name());
    }

    @Test
    void rejectsMalformedShapesIncludingDuplicateAndTrailingContent() {
        for (String invalid : new String[] {
                "", "[]", "{}", JSON + "{}", JSON + "garbage",
                JSON.replace("null", "true"), JSON.replace("null", "123"),
                JSON.replace("null", "{}"), JSON.replace("null", "[]"),
                JSON.replace("full_name", "postal_code"),
                JSON.replace("full_name", "other"),
                JSON.replace("}", ",\"extra\":null}"),
                JSON.replace("}", ",\"street_address\":null}")
        }) {
            assertThrows(IllegalArgumentException.class, () -> BillSchema.read(invalid), invalid);
        }
    }
}
