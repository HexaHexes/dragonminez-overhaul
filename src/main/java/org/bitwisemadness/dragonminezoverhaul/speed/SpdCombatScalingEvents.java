//? if forge {
package org.bitwisemadness.dragonminezoverhaul.speed;

import com.dragonminez.common.events.DMZEvent;

/**
 * SPD combat scaling (overhaul issue #1 WP2c): the ki-attack cooldown
 * event is rewritten before DMZ applies it - design derived from
 * DragonMineZ-Overhaul by Lirou Mage (GPL-3.0), see CREDITS.txt.
 *
 * <p>Strike-cast and dash cooldown reductions ride their own machinery
 * (pending reductions) and land with the dash batch (WP2d).</p>
 */
public final class SpdCombatScalingEvents {

    private SpdCombatScalingEvents() {
    }

    /**
     * Shrinks the ki-attack cooldown by the player's SPD reduction
     * (game bus, server side).
     *
     * @param event the fire event carrying the stock cooldown
     */
    public static void onKiAttackFire(DMZEvent.KiAttackFireEvent event) {
        double reduction = SpeedCurves.spdCooldownReduction(event.getStatsData());
        if (reduction <= 0.0D) {
            return;
        }
        event.setCooldownTicks(
                SpeedCurves.reduceTicks(event.getCooldownTicks(), reduction));
    }
}
//?}
