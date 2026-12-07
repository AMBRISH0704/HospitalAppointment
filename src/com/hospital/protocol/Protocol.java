package com.hospital.protocol;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Shared TCP text-protocol constants and input normalization helpers.
 */
public final class Protocol {
    public static final int DEFAULT_PORT = 5000;
    public static final String DEFAULT_HOST = "localhost";

    public static final String DELIMITER = "|";
    public static final String DELIMITER_REGEX = "\\|";
    public static final String END_OF_RESPONSE = "<<END>>";

    public static final String STATUS_OK = "OK";
    public static final String STATUS_ERROR = "ERROR";

    public static final String CMD_REGISTER_PATIENT = "REGISTER_PATIENT";
    public static final String CMD_VIEW_DOCTORS = "VIEW_DOCTORS";
    public static final String CMD_VIEW_DOCTOR_DETAILS = "VIEW_DOCTOR_DETAILS";
    public static final String CMD_VIEW_SLOTS = "VIEW_SLOTS";
    public static final String CMD_BOOK_APPOINTMENT = "BOOK_APPOINTMENT";
    public static final String CMD_VIEW_MY_APPOINTMENTS = "VIEW_MY_APPOINTMENTS";
    public static final String CMD_CANCEL_APPOINTMENT = "CANCEL_APPOINTMENT";
    public static final String CMD_SEARCH_DOCTOR = "SEARCH_DOCTOR";
    public static final String CMD_EXIT = "EXIT";

    private static final DateTimeFormatter CANONICAL_TIME_FMT =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);

    private static final DateTimeFormatter[] ACCEPTED_TIME_FORMATS = new DateTimeFormatter[] {
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("hh:mma", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("h:mma", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("H:mm", Locale.ENGLISH)
    };

    private Protocol() {
    }

    /**
     * Checks whether an input value is safe to embed in pipe-delimited frames.
     */
    public static boolean containsReservedChars(String value) {
        return value != null && (value.contains("|") || value.contains("\n") || value.contains("\r"));
    }

    /**
     * Normalizes user-entered time strings (e.g. "14:00", "2:00 pm", "02:00 PM")
     * into canonical "hh:mm a" format, or returns null if unparseable.
     */
    public static String normalizeTimeSlot(String rawTime) {
        if (rawTime == null) {
            return null;
        }
        String cleaned = rawTime.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ENGLISH);
        for (DateTimeFormatter formatter : ACCEPTED_TIME_FORMATS) {
            try {
                LocalTime parsed = LocalTime.parse(cleaned, formatter);
                return parsed.format(CANONICAL_TIME_FMT).toUpperCase(Locale.ENGLISH);
            } catch (DateTimeParseException ignored) {
                // Try next supported format.
            }
        }
        return null;
    }
}
