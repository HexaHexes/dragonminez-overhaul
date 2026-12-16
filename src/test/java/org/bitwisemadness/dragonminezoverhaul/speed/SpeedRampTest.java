//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Pins the SPD curve as pure math (overhaul issue #1 WP2b): reference
 * conversion, soft-cap squeeze, quadratic sprint ramp, attack floor,
 * and the ramp step the server engine and its client mirror share.
 *
 * <p>The numbers double as the acceptance record for the movement
 * engine: the gametests drive the same functions through live
 * modifiers, so a drift between the two shows up in both places.</p>
 */
class SpeedRampTest {

    private static final double EPS = 1.0E-9D;

    @Test
    void referenceConversionScalesLinearlyAndGuards() {
        assertEquals(50.0D, SpeedRamp.scaledBonusPercent(10000.0D, 10000.0D, 0.5D), EPS);
        assertEquals(100.0D, SpeedRamp.scaledBonusPercent(20000.0D, 10000.0D, 0.5D), EPS);
        assertEquals(0.0D, SpeedRamp.scaledBonusPercent(-5.0D, 10000.0D, 0.5D), EPS);
        // Guards: a non-positive reference clamps to 1, a negative bonus to 0.
        assertEquals(SpeedRamp.scaledBonusPercent(500.0D, 1.0D, 0.5D),
                SpeedRamp.scaledBonusPercent(500.0D, 0.0D, 0.5D), EPS);
        assertEquals(0.0D, SpeedRamp.scaledBonusPercent(500.0D, 10000.0D, -1.0D), EPS);
    }

    @Test
    void softCapPassesBelowAndSqueezesOverflow() {
        assertEquals(500.0D, SpeedRamp.softCap(500.0D, 1200.0D, 0.0005D), EPS);
        assertEquals(1200.4D, SpeedRamp.softCap(2000.0D, 1200.0D, 0.0005D), EPS);
        // At the cap the squeeze starts exactly at the threshold.
        assertEquals(1200.0D, SpeedRamp.softCap(1200.0D, 1200.0D, 0.5D), EPS);
        // Guards: a negative bonus clamps to 0, a negative cap to 0,
        // a negative efficiency to 0 (full squeeze, cap untouched).
        assertEquals(0.0D, SpeedRamp.softCap(-10.0D, 1200.0D, 0.5D), EPS);
        assertEquals(SpeedRamp.softCap(500.0D, 0.0D, 0.5D),
                SpeedRamp.softCap(500.0D, -1.0D, 0.5D), EPS);
        assertEquals(1200.0D, SpeedRamp.softCap(2000.0D, 1200.0D, -1.0D), EPS);
    }

    @Test
    void rampGatesAboveTheBaseCapOnly() {
        // At/below the base cap always available, sprint or not.
        assertEquals(80.0D, SpeedRamp.ramped(80.0D, 100.0D, 1.0D, false), EPS);
        // Above the cap: pinned without sprint, quadratic with progress.
        assertEquals(100.0D, SpeedRamp.ramped(180.0D, 100.0D, 1.0D, false), EPS);
        assertEquals(120.0D, SpeedRamp.ramped(180.0D, 100.0D, 0.5D, true), EPS);
        assertEquals(180.0D, SpeedRamp.ramped(180.0D, 100.0D, 1.0D, true), EPS);
        // Guards: negative inputs clamp to zero, progress clamps to [0, 1]
        // (so an overshooting progress still unlocks the full bonus).
        assertEquals(0.0D, SpeedRamp.ramped(-5.0D, 100.0D, 1.0D, true), EPS);
        assertEquals(180.0D, SpeedRamp.ramped(180.0D, 100.0D, 9.0D, true), EPS);
    }

    @Test
    void attackFloorOffsetsHalfTheStrengthPenalty() {
        assertEquals(30.0D, SpeedRamp.attackBonusPercent(50.0D, 40.0D, true, 0.6D), EPS);
        // 0 SPD / 100 STR floors at (0.6 - 1) x 100 = -40, not -50.
        assertEquals(-40.0D, SpeedRamp.attackBonusPercent(0.0D, 100.0D, true, 0.6D), EPS);
        // With the STR offset off, only SPD drives the swing.
        assertEquals(50.0D, SpeedRamp.attackBonusPercent(50.0D, 100.0D, false, 0.6D), EPS);
        // A negative SPD reads as zero bonus: the floor never drags a
        // penalty onto a player who simply has no SPD to spend.
        assertEquals(0.0D, SpeedRamp.attackBonusPercent(-100.0D, 0.0D, true, 0.6D), EPS);
    }

    @Test
    void progressClampsToTheUnitInterval() {
        assertEquals(1.0D, SpeedRamp.progress(99999.0D, 80.0D), EPS);
        assertEquals(0.0D, SpeedRamp.progress(-5.0D, 80.0D), EPS);
        assertEquals(0.5D, SpeedRamp.progress(40.0D, 80.0D), EPS);
        // A degenerate ramp length still yields a usable progress.
        assertEquals(1.0D, SpeedRamp.progress(5.0D, 0.0D), EPS);
    }

    @Test
    void stepRampBuildsToTheCapAndDecaysToZero() {
        // Builds one tick at a time, never past the effective length.
        assertEquals(1, SpeedRamp.stepRamp(0, true, 80, 1));
        assertEquals(41, SpeedRamp.stepRamp(40, true, 80, 1));
        assertEquals(80, SpeedRamp.stepRamp(79, true, 80, 1));
        assertEquals(80, SpeedRamp.stepRamp(80, true, 80, 1));
        // A sprint-skill-shortened ramp caps at its own effective length.
        assertEquals(40, SpeedRamp.stepRamp(45, true, 40, 1));
        // Decays by the step, floors at zero, and ignores a bad step.
        assertEquals(79, SpeedRamp.stepRamp(80, false, 80, 1));
        assertEquals(75, SpeedRamp.stepRamp(80, false, 80, 5));
        assertEquals(0, SpeedRamp.stepRamp(3, false, 80, 5));
        assertEquals(0, SpeedRamp.stepRamp(0, false, 80, 0));
        // Negative inherited ticks sanitize upward.
        assertEquals(1, SpeedRamp.stepRamp(-4, true, 80, 1));
        assertEquals(0, SpeedRamp.stepRamp(-4, false, 80, 1));
    }
}
//?}
