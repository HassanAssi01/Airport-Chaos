package airportchaos.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;

// I store every timestamp as minutes since 2000-01-01, so comparing times is a plain int compare.
public class TimeUtil {
    public static final int MINUTES_PER_DAY = 24 * 60;
    private static final LocalDateTime BASE = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final int MAX_YEAR = 2999;
    // I use STRICT resolving so impossible dates like 2026-02-30 are rejected.
    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);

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

    public static String format(int totalMinutes) {
        return BASE.plusMinutes(totalMinutes).format(FORMAT);
    }

    public static String formatClock(int totalMinutes) {
        int minuteOfDay = totalMinutes % MINUTES_PER_DAY;
        return String.format("%02d:%02d", minuteOfDay / 60, minuteOfDay % 60);
    }

    public static int startOfDay(int totalMinutes) {
        return (totalMinutes / MINUTES_PER_DAY) * MINUTES_PER_DAY;
    }

    public static boolean looksLikeDate(String text) {
        return text.length() == 10 && text.charAt(4) == '-' && text.charAt(7) == '-';
    }

    public static boolean looksLikeClock(String text) {
        return text.length() == 5 && text.charAt(2) == ':';
    }
}
