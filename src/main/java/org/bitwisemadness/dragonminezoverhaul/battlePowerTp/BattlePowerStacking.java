//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

/**
 * How two TP multipliers fold into one (charter issue #42, step 1; the
 * absorbed mod's settings model, re-declared as our own enum).
 *
 * <p>{@code ADDITIVE} counts the base once ({@code N + B - 1}, so two
 * 1.25x boosts stack to 1.5x); {@code MULTIPLICATIVE} multiplies them
 * ({@code N x B}, so two 1.25x boosts stack to 1.5625x).</p>
 */
public enum BattlePowerStacking {

    /** The base counts once: {@code N + B - 1}. */
    ADDITIVE,

    /** Boosts compound: {@code N x B}. */
    MULTIPLICATIVE
}
//?}
