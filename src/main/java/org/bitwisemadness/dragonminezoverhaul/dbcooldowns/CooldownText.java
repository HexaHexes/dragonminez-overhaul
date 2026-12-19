//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

/**
 * Formats a remaining cooldown the way the blocked messages show it: whole
 * units, largest first, and nothing that reads as zero (charter issue #36
 * step 2). The rules are the absorbed mod's: seconds below a minute,
 * otherwise minutes rounded up and split into days, hours and minutes.
 */
public final class CooldownText {

    private static final long SECOND = 1_000L;
    private static final long MINUTE = 60 * SECOND;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;

    private CooldownText() {
    }

    /**
     * Formats a remaining time compactly, e.g. {@code 2d3h5m}.
     *
     * @param millis the remaining time; zero or less reads as expired
     * @return the compact text, seconds only below a minute
     */
    public static String format(long millis) {
        if (millis <= 0L) {
            return "0s";
        }
        long seconds = (millis + SECOND - 1) / SECOND;
        if (millis < MINUTE) {
            return seconds + "s";
        }
        long minutes = (millis + MINUTE - 1) / MINUTE;
        long days = minutes / (DAY / MINUTE);
        long hours = (minutes % (DAY / MINUTE)) / (HOUR / MINUTE);
        long rest = minutes % (HOUR / MINUTE);
        StringBuilder text = new StringBuilder();
        if (days > 0L) {
            text.append(days).append('d');
        }
        if (hours > 0L) {
            text.append(hours).append('h');
        }
        if (rest > 0L || text.length() == 0) {
            text.append(rest).append('m');
        }
        return text.toString();
    }
}
//?}
