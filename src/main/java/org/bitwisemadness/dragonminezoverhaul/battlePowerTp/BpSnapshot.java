//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

/**
 * One player's battle-power view (charter issue #42, step 4): the
 * settings the run uses, the underlying strength, and the active battle
 * power - everything the client surfaces need, computed server-side and
 * synced. The factor and the selected power derive from these.
 *
 * @param settings the settings the run uses
 * @param base the underlying strength (BASE_FORM power)
 * @param current the active battle power (CURRENT_FORM power)
 */
public record BpSnapshot(BattlePowerSettings settings, double base,
        double current) {

    /**
     * The battle power the configured source selects.
     *
     * @return the selected battle power
     */
    public double selected() {
        if (settings.source() == BattlePowerSource.CURRENT_FORM) {
            return current;
        }
        return base;
    }

    /**
     * The multiplier the selected battle power earns.
     *
     * @return the scaling factor
     */
    public double multiplier() {
        return settings.multiplier(selected());
    }
}
//?}
