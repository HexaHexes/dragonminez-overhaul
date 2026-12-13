//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.client;

import com.dragonminez.client.flight.CombatFlightHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reaches DMZ's private sustained-direction field so the flight
 * controller keeps the dash line after the impulse (design derived
 * from DragonMineZ-Overhaul by Lirou Mage, GPL-3.0 - see CREDITS.txt).
 * Static field, static invoker-style accessor - no cast, no instance.
 */
@Mixin(value = CombatFlightHandler.class, remap = false)
public interface CombatFlightHandlerAccessor {

    /**
     * Sets the sustained flight direction.
     *
     * @param direction 0 forward, 1 back, 2 left, 3 right
     */
    @Accessor("sustainedDir")
    static void cultivation$setSustainedDir(int direction) {
        throw new AssertionError("mixin accessor not applied");
    }
}
//?}
