//? if forge {
package org.bitwisemadness.dragonminezoverhaul.init;

import com.dragonminez.common.init.EntityAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * The flight channel's attribute seam (overhaul issue #1 WP2b): DragonMineZ
 * 2.2.1 registers {@code dragonminez:fly_speed} (default 0.35, syncable)
 * but never attaches it to players - its own flight code falls back to the
 * stock scale. Attaching it with the attribute's own default keeps that
 * stock math bit-identical (0.35/0.35 = 1, same as the absent-attribute
 * branch) while giving the SPD flight modifier a live home.
 *
 * <p>Registered through forge's attribute-modification event (mod bus),
 * the same seam the WP2 groundwork used for the retired spiritual row.</p>
 */
public final class SpeedAttributes {

    private SpeedAttributes() {
    }

    /**
     * Registers the player-modification listener (mod bus).
     *
     * @param modBus the mod event bus
     */
    public static void register(IEventBus modBus) {
        modBus.addListener(SpeedAttributes::onEntityAttributeModification);
    }

    private static void onEntityAttributeModification(EntityAttributeModificationEvent event) {
        Attribute flySpeed = EntityAttributes.FLY_SPEED.get();
        if (!event.has(EntityType.PLAYER, flySpeed)) {
            event.add(EntityType.PLAYER, flySpeed);
        }
    }
}
//?}
