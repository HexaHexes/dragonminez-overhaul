//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Pins the blocked messages' duration text (charter issue #36 step 2):
 * seconds below a minute, otherwise minutes rounded up and split into
 * days, hours and minutes with no zero units.
 */
class CooldownTextTest {

    @Test
    void expiredTimeReadsAsZeroSeconds() {
        assertEquals("0s", CooldownText.format(0L));
        assertEquals("0s", CooldownText.format(-5_000L));
    }

    @Test
    void subMinuteTimeRoundsUpToSeconds() {
        assertEquals("1s", CooldownText.format(1L));
        assertEquals("45s", CooldownText.format(45_000L));
        assertEquals("60s", CooldownText.format(59_001L));
    }

    @Test
    void minuteAndUpRoundsUpToWholeMinutes() {
        assertEquals("1m", CooldownText.format(60_000L));
        assertEquals("2m", CooldownText.format(119_999L));
        assertEquals("2m", CooldownText.format(90_000L));
    }

    @Test
    void largerUnitsAppendWithoutZeroUnits() {
        assertEquals("1h", CooldownText.format(3_600_000L));
        assertEquals("1h1m", CooldownText.format(3_660_000L));
        assertEquals("1d", CooldownText.format(86_400_000L));
        assertEquals("2d3h5m", CooldownText.format(
                2L * 86_400_000L + 3L * 3_600_000L + 5L * 60_000L));
    }
}
//?}
