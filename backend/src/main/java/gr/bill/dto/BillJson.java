package gr.bill.dto;

import jakarta.json.Json;
import jakarta.json.JsonException;
import jakarta.json.stream.JsonParser.Event;

import java.io.StringReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Both model output and edited submissions cross the same strict JSON boundary. */
public final class BillJson {
    public static final List<String> FIELDS = List.of(
            "full_name", "street_address", "postal_code", "city_or_area", "supply_number");

    private BillJson() {}

    public static Bill parse(String json) {
        if (json == null) throw new IllegalArgumentException();

        // Stream the flat object so duplicate keys cannot silently overwrite a value.
        Map<String, String> values = new HashMap<>();
        try (var parser = Json.createParser(new StringReader(json))) {
            if (parser.next() != Event.START_OBJECT) throw new IllegalArgumentException();
            for (int i = 0; i < FIELDS.size(); i++) {
                if (parser.next() != Event.KEY_NAME) throw new IllegalArgumentException();
                String key = parser.getString();
                if (!FIELDS.contains(key) || values.containsKey(key)) throw new IllegalArgumentException();
                String value = switch (parser.next()) {
                    case VALUE_STRING -> parser.getString();
                    case VALUE_NULL -> null;
                    default -> throw new IllegalArgumentException();
                };
                values.put(key, value);
            }
            if (parser.next() != Event.END_OBJECT || parser.hasNext()) throw new IllegalArgumentException();
        } catch (JsonException | java.util.NoSuchElementException ex) {
            // Parser errors can include input fragments.
            throw new IllegalArgumentException();
        }
        return new Bill(values.get("full_name"), values.get("street_address"), values.get("postal_code"),
                values.get("city_or_area"), values.get("supply_number"));
    }
}
