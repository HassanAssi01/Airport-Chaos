package airportchaos.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;

/**
 * Converts "YYYY-MM-DD HH:MM" to minutes since 2000-01-01 00:00 and back, using java.time.
 * STRICT parsing rejects invalid dates and times (e.g. Feb 30, 25:00, 9:00 without a leading zero).
 */
public class TimeUtil {

    public static final int MINUTES_PER_DAY = 24 * 60;
    private static final LocalDateTime BASE = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final int MAX_YEAR = 2999;
    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);

    /** Parses "YYYY-MM-DD HH:MM" into minutes since 2000-01-01 00:00. */
    public static int parse(String text) throws AirportException {
        if (text == null) {
            throw new AirportException("Missing timestamp");
        }
        LocalDateTime time;
        try {
            time = LocalDateTime.parse(text.trim(), FORMAT);
        } catch (DateTimeParseException e) {
            throw new AirportException("Invalid timestamp '" + text + "' (expected a real date and time as YYYY-MM-DD HH:MM)");
        }
        if (time.getYear() < BASE.getYear() || time.getYear() > MAX_YEAR) {
            throw new AirportException("Year out of range in '" + text + "' (allowed " + BASE.getYear() + "-" + MAX_YEAR + ")");
        }
        return (int) ChronoUnit.MINUTES.between(BASE, time);
    }

    /** Converts minutes since 2000-01-01 00:00 back to "YYYY-MM-DD HH:MM". */
    public static String format(int totalMinutes) {
        return BASE.plusMinutes(totalMinutes).format(FORMAT);
    }

    /** Returns only the "HH:MM" part. */
    public static String formatClock(int totalMinutes) {
        int minuteOfDay = totalMinutes % MINUTES_PER_DAY;
        return String.format("%02d:%02d", minuteOfDay / 60, minuteOfDay % 60);
    }

    /** Returns the minute value of 00:00 on the same day. */
    public static int startOfDay(int totalMinutes) {
        return (totalMinutes / MINUTES_PER_DAY) * MINUTES_PER_DAY;
    }

    /** True if the text looks like a date "YYYY-MM-DD" (used to join unquoted timestamps). */
    public static boolean looksLikeDate(String text) {
        return text.length() == 10 && text.charAt(4) == '-' && text.charAt(7) == '-';
    }

    /** True if the text looks like a clock time "HH:MM". */
    public static boolean looksLikeClock(String text) {
        return text.length() == 5 && text.charAt(2) == ':';
    }
}
