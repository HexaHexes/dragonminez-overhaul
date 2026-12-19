//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Pins the duration syntax (charter issue #36 step 1, acceptance:
 * "duration parse/format incl. max/negative rejection").
 *
 * <p>The accepted spellings are the ones the source mod's config and
 * messages used, so an admin editing a value by hand after the swap gets
 * the same answer, and the 3650-day ceiling is the same number the 0..87600
 * hour config range tops out at.</p>
 */
class DurationParserTest {

    private static final long DAY = 86_400_000L;
    private static final long HOUR = 3_600_000L;
    private static final long MINUTE = 60_000L;

    @Test
    void parsesEverySpellTheSourceModAccepted() {
        assertEquals(30_000L, DurationParser.parse("30s"));
        assertEquals(5L * MINUTE, DurationParser.parse("5m"));
        assertEquals(30L * MINUTE, DurationParser.parse("30m"));
        assertEquals(HOUR, DurationParser.parse("1h"));
        assertEquals(2L * HOUR, DurationParser.parse("2h"));
        assertEquals(12L * HOUR, DurationParser.parse("12h"));
        assertEquals(24L * HOUR, DurationParser.parse("24h"));
        assertEquals(48L * HOUR, DurationParser.parse("48h"));
        assertEquals(72L * HOUR, DurationParser.parse("72h"));
        assertEquals(DAY, DurationParser.parse("1d"));
        assertEquals(2L * DAY, DurationParser.parse("2d"));
        assertEquals(3L * DAY, DurationParser.parse("3d"));
        assertEquals(DAY + 12L * HOUR, DurationParser.parse("1d12h"));
    }

    @Test
    void unitsAreCaseInsensitive() {
        assertEquals(HOUR, DurationParser.parse("1H"));
        assertEquals(DAY, DurationParser.parse("1D"));
        assertEquals(5L * MINUTE, DurationParser.parse("5M"));
    }

    @Test
    void acceptsExactlyTheConfiguredCeiling() {
        assertEquals(DurationParser.MAX_MILLIS, DurationParser.parse("3650d"));
        assertEquals(DurationParser.MAX_MILLIS, 87_600L * HOUR);
        DurationParser.validate(DurationParser.MAX_MILLIS);
    }

    @Test
    void rejectsOverLongAndNegativeInput() {
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse("3651d"));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.validate(-1L));
        assertThrows(IllegalArgumentException.class,
                () -> DurationParser.validate(DurationParser.MAX_MILLIS + 1L));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse("-1h"));
    }

    @Test
    void rejectsAnythingThatIsNotAWholeDuration() {
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse(null));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse(""));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse("soon"));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse("1x"));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse("1h2"));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse("1h 30m"));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse("1h!"));
        assertThrows(IllegalArgumentException.class, () -> DurationParser.parse("h"));
    }

    @Test
    void formatsBackIntoTheSameSyntax() {
        assertEquals("0s", DurationParser.format(0L));
        assertEquals("30s", DurationParser.format(30_000L));
        assertEquals("1m", DurationParser.format(MINUTE));
        assertEquals("1h", DurationParser.format(HOUR));
        assertEquals("24h", DurationParser.format(DAY));
        assertEquals("36h", DurationParser.format(DAY + 12L * HOUR));
        assertEquals("1d1h1m1s", DurationParser.format(90_061_000L));
        assertEquals("87600h", DurationParser.format(DurationParser.MAX_MILLIS));
    }

    @Test
    void formattedDurationsParseBackToTheSameValue() {
        long[] samples = {0L, 30_000L, MINUTE, HOUR, DAY, DAY + 12L * HOUR,
                90_061_000L, DurationParser.MAX_MILLIS};
        for (long sample : samples) {
            assertEquals(sample, DurationParser.parse(DurationParser.format(sample)),
                    "round trip lost " + sample);
        }
    }
}
//?}
