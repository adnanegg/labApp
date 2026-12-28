package ma.autovisa.domain;

import java.util.Locale;
import ma.autovisa.error.InvalidInputException;

/**
 * Plate number in canonical form: "12345 a 6" and "12345-A-6" denote the same plate.
 * The value is normalised on construction, so the record's equality is enough to recognise a vehicle.
 */
public record PlateNumber(String value) {
    public PlateNumber {
        if (value == null || value.isBlank())
            throw new InvalidInputException("Enter a plate number.");
        value = value.strip().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-|/]+", "-");
        if (value.length() > 20)
            throw new InvalidInputException("A plate number has at most 20 characters.");
    }

    /** Check required on registration only: a search accepts any input. */
    public void requireValidFormat() {
        if (!value.matches("[\\p{L}\\p{N}]+(-[\\p{L}\\p{N}]+)*"))
            throw new InvalidInputException("“" + value + "” is not a plate number: letters, digits and hyphens only.");
    }

    @Override public String toString() { return value; }
}
