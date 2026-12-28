//? if forge {
package org.bitwisemadness.dragonminezoverhaul.balance;

import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The absorbed mod's two balance presets (charter issue #42 step 3),
 * pinned from its {@code BalanceCommands} bytecode: both write all five
 * toggles in one pass - master, gravity, progression, defense, TP cost -
 * and neither ever touches the reference level.
 */
public final class BalancePresets {

    /** How many toggles a preset writes, in the source's own order. */
    public static final int TOGGLE_COUNT = 5;

    private BalancePresets() {
    }

    /**
     * @param preset {@code native} or {@code extended}
     * @return the five toggle values the preset writes, in source order
     * @throws IllegalArgumentException on any other preset name
     */
    public static boolean[] mapping(String preset) {
        boolean value = switch (preset) {
            case "native" -> false;
            case "extended" -> true;
            default -> throw new IllegalArgumentException(
                    "unknown balance preset: " + preset);
        };
        return new boolean[] {value, value, value, value, value};
    }

    /**
     * Writes a preset over the live config, in the source's own order.
     * A config that has not loaded yet records nothing.
     *
     * @param preset {@code native} or {@code extended}
     * @throws IllegalArgumentException on any other preset name
     */
    public static void apply(String preset) {
        boolean[] values = mapping(preset);
        OverhaulConfig.applyBalanceFixPreset(values[0], values[1],
                values[2], values[3], values[4]);
    }
}
//?}