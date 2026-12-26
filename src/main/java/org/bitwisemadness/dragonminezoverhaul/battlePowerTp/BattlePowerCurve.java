//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

/**
 * How battle power maps onto a TP multiplier (charter issue #42, step 1;
 * the absorbed mod's settings model, re-declared as our own enum).
 *
 * <p>{@code PROGRESSIVE_POWER} curves through the three configured
 * anchors; {@code LEGACY_LINEAR} is the absorbed mod's original
 * {@code max(1, BP / 1,000,000)}.</p>
 */
public enum BattlePowerCurve {

    /** The power curve through the low/mid/target anchors. */
    PROGRESSIVE_POWER,

    /** The original linear mapping: one multiplier per million BP. */
    LEGACY_LINEAR
}
//?}
