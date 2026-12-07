package com.webappfoundation.site.common;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Small static helpers shared by the cafe's request validators. */
public final class SiteValidation {

    private static final Pattern TIME = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final DateTimeFormatter HUMAN_TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter HUMAN_DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private SiteValidation() {
    }

    /** Normalises an Indian mobile number to +91XXXXXXXXXX, or returns null when it is not valid. */
    public static String normalizeIndianPhone(String raw) {
        if (raw == null) {
            return null;
        }
        String d = raw.replaceAll("[\\s\\-()]", "");
        if (d.startsWith("+91")) {
            d = d.substring(3);
        } else if (d.startsWith("91") && d.length() == 12) {
            d = d.substring(2);
        } else if (d.startsWith("0") && d.length() == 11) {
            d = d.substring(1);
        }
        if (!d.matches("[6-9]\\d{9}")) {
            return null;
        }
        return "+91" + d;
    }

    public static LocalDate parseDate(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(v.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Parses a 24h "HH:mm" wall-clock time, or null. */
    public static LocalTime parseTime(String v) {
        if (v == null || !TIME.matcher(v.trim()).matches()) {
            return null;
        }
        return LocalTime.parse(v.trim());
    }

    public static String trimToNull(String v) {
        if (v == null) {
            return null;
        }
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    /** Validates a person's name (2–60 chars) and adds a message when invalid. Returns the trimmed name. */
    public static String checkName(String raw, List<String> errors) {
        String name = trimToNull(raw);
        if (name == null || name.length() < 2 || name.length() > 60) {
            errors.add("Please enter a name (2–60 characters).");
        }
        return name;
    }

    /** Validates an Indian mobile number and adds a message when invalid. Returns the normalised number. */
    public static String checkPhone(String raw, List<String> errors) {
        String phone = normalizeIndianPhone(raw);
        if (phone == null) {
            errors.add("Please enter a valid 10-digit Indian mobile number.");
        }
        return phone;
    }

    /** Optional free text up to {@code max} characters. */
    public static String checkOptionalText(String raw, int max, String field, List<String> errors) {
        String v = trimToNull(raw);
        if (v != null && v.length() > max) {
            errors.add(field + " can be at most " + max + " characters.");
        }
        return v;
    }

    public static void requireUser(Integer userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first");
        }
    }

    public static String humanTime(LocalDateTime t) {
        return t == null ? "" : HUMAN_TIME.format(t);
    }

    public static String humanDate(LocalDate d) {
        return d == null ? "" : HUMAN_DATE.format(d);
    }

    public static String hhmm(LocalTime t) {
        return t == null ? null : String.format("%02d:%02d", t.getHour(), t.getMinute());
    }

    public static String truncate(String v, int max) {
        if (v == null) {
            return null;
        }
        return v.length() <= max ? v : v.substring(0, max);
    }

    public static boolean parseBool(String v, boolean dflt) {
        if (v == null || v.isBlank()) {
            return dflt;
        }
        String t = v.trim().toLowerCase(Locale.ROOT);
        return t.equals("true") || t.equals("yes") || t.equals("y") || t.equals("1");
    }

    public static Integer parseInt(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Long parseLong(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static java.math.BigDecimal parseDecimal(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return new java.math.BigDecimal(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
