package com.gis.db;

import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;

/** The month and year for which water is requested (not the date the request was submitted). */
public final class SupplyPeriod {

    private SupplyPeriod() { }

    public static final String[] SEASONS = { "Kharif", "Rabi", "Summer" };

    public static String monthName(int month) {
        return Month.of(month).getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }

    /** "December 2027"; falls back to the old free-text value for requests made before the supply year existed. */
    public static String label(Integer month, Integer year, String legacy) {
        if (month != null && year != null && month >= 1 && month <= 12) {
            return monthName(month) + " " + year;
        }
        if (year != null && month == null && legacy != null && !legacy.isBlank()) {
            return legacy.trim() + " " + year;
        }
        return legacy == null || legacy.isBlank() ? "-" : legacy.trim();
    }
}
