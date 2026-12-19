//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The {@code 5m / 30m / 2h / 1d12h} duration syntax.
 *
 * <p>Accepts a run of {@code <number><unit>} parts in seconds, minutes,
 * hours or days, case-insensitively and with nothing else in the string;
 * rejects anything above {@link #MAX_MILLIS} or below zero. The accepted
 * spellings and the printed form are pinned so messages and config values
 * read the same before and after the source-mod swap (charter issue #36
 * step 1).</p>
 */
public final class DurationParser {

    /** The ceiling: 3650 days in milliseconds. */
    public static final long MAX_MILLIS = 315_360_000_000L;

    /** The single message every rejection carries. */
    public static final String ERROR =
            "Invalid duration. Examples: 5m, 2h, 1d12h. Maximum: 3650d; negative times are not allowed.";

    private static final Pattern PART = Pattern.compile("([0-9]+)([smhd])");

    private static final long SECOND_MILLIS = 1_000L;
    private static final long MINUTE_MILLIS = 60_000L;
    private static final long HOUR_MILLIS = 3_600_000L;
    private static final long DAY_MILLIS = 86_400_000L;

    private static final long SECONDS_PER_DAY = 86_400L;
    private static final long SECONDS_PER_HOUR = 3_600L;
    private static final long SECONDS_PER_MINUTE = 60L;
    private static final long HOURS_PER_DAY = 24L;

    private DurationParser() {
    }

    /**
     * Parses a duration string.
     *
     * @param text for example {@code "5m"} or {@code "1d12h"}
     * @return the duration in milliseconds
     * @throws IllegalArgumentException for null, empty, malformed, negative
     *     or over-long input
     */
    public static long parse(String text) {
        if (text == null || text.isEmpty()) {
            throw new IllegalArgumentException(ERROR);
        }
        String lower = text.toLowerCase(Locale.ROOT);
        Matcher matcher = PART.matcher(lower);
        long total = 0L;
        int index = 0;
        try {
            while (matcher.find()) {
                if (matcher.start() != index) {
                    throw new IllegalArgumentException(ERROR);
                }
                long amount = Long.parseLong(matcher.group(1));
                total = Math.addExact(total,
                        Math.multiplyExact(amount, unitMillis(matcher.group(2))));
                index = matcher.end();
            }
        } catch (ArithmeticException | NumberFormatException overflow) {
            throw new IllegalArgumentException(ERROR, overflow);
        }
        if (index != text.length()) {
            throw new IllegalArgumentException(ERROR);
        }
        validate(total);
        return total;
    }

    /**
     * Checks a duration against the accepted range.
     *
     * @param millis the duration in milliseconds
     * @throws IllegalArgumentException when negative or above 3650 days
     */
    public static void validate(long millis) {
        if (millis < 0L || millis > MAX_MILLIS) {
            throw new IllegalArgumentException(ERROR);
        }
    }

    /**
     * Prints a duration back in the syntax {@link #parse} accepts.
     *
     * @param millis the duration in milliseconds
     * @return {@code "0s"}, whole hours or minutes, or the
     *     {@code d/h/m/s} parts joined, for example {@code "1d1h1m1s"}
     */
    public static String format(long millis) {
        if (millis == 0L) {
            return "0s";
        }
        if (millis % HOUR_MILLIS == 0L) {
            return (millis / HOUR_MILLIS) + "h";
        }
        if (millis % MINUTE_MILLIS == 0L) {
            return (millis / MINUTE_MILLIS) + "m";
        }
        long seconds = millis / SECOND_MILLIS;
        long days = seconds / SECONDS_PER_DAY;
        long hours = (seconds / SECONDS_PER_HOUR) % HOURS_PER_DAY;
        long minutes = (seconds / SECONDS_PER_MINUTE) % SECONDS_PER_MINUTE;
        return (days > 0L ? days + "d" : "")
                + (hours > 0L ? hours + "h" : "")
                + (minutes > 0L ? minutes + "m" : "")
                + (seconds % SECONDS_PER_MINUTE) + "s";
    }

    private static long unitMillis(String unit) {
        return switch (unit) {
            case "s" -> SECOND_MILLIS;
            case "m" -> MINUTE_MILLIS;
            case "h" -> HOUR_MILLIS;
            case "d" -> DAY_MILLIS;
            default -> throw new IllegalArgumentException(ERROR);
        };
    }
}
//?}
