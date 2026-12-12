package gr.bill.dto;

import jakarta.json.bind.annotation.JsonbNillable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Extraction may return gaps. Only the reviewed form must pass these constraints. */
@JsonbNillable
public record Bill(
        @NotBlank @Size(max = MAX_LENGTH) String full_name,
        @NotBlank @Size(max = MAX_LENGTH) String street_address,
        @NotBlank @Pattern(regexp = POSTAL_PATTERN) String postal_code,
        @NotBlank @Size(max = MAX_LENGTH) String city_or_area,
        @NotBlank @Pattern(regexp = SUPPLY_PATTERN) String supply_number) {

    public static final int MAX_LENGTH = 150;
    public static final String POSTAL_PATTERN = "[0-9]{3} ?[0-9]{2}";
    public static final String SUPPLY_PATTERN = "[0-9](?:[ -]?[0-9]){7,13}";
}
