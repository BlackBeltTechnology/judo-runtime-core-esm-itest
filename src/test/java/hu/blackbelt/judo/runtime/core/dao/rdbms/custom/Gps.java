package hu.blackbelt.judo.runtime.core.dao.rdbms.custom;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;

@Getter
@Builder
@EqualsAndHashCode
public class Gps {

    private final double latitude;

    private final double longitude;

    @Override
    public String toString() {
        return latitude + "," + longitude;
    }

    public static Gps parseString(final String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        } else {
            final String[] parts = value.split(",");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid GPS: " + value);
            } else {
                return Gps.builder().latitude(Double.parseDouble(parts[0])).longitude(Double.parseDouble(parts[1])).build();
            }
        }
    }

    public static String asString(final String value) {
        Gps gps = parseString(value);
        return gps != null ? gps.toString() : null;
    }
}
