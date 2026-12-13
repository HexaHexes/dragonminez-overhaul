//? if forge {
package org.bitwisemadness.dragonminezoverhaul.init;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;

/**
 * This mod's attributes: the spiritual stat row and the ki sub-stats
 * (density = multiplier on ki amount, purity = multiplier on ki damage -
 * semantics fixed in cultivation#1).
 *
 * <p>Registered through forge's attribute-modification event (mod bus),
 * so they exist on players from day one for cultivation M2/M4 to write;
 * their UI rows follow in the spiritual-row slot. The SPD slot is NOT
 * here: it is DMZ's existing {@code strike_power} attribute reworked in
 * place (WP2a).</p>
 */
public final class ModAttributes {

    /** Deferred registration under our namespace. */
    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES,
                    DragonMineZOverhaul.MOD_ID);

    /** The spiritual stat row (upper dantian), default 0. */
    public static final RegistryObject<Attribute> SPIRITUAL =
            register("spiritual", 0.0D, 0.0D, 10000.0D);

    /** Ki density - multiplier on how much ki you hold, default 1.0. */
    public static final RegistryObject<Attribute> KI_DENSITY =
            register("ki_density", 1.0D, 0.0D, 1000.0D);

    /** Ki purity - multiplier on how hard each ki point hits, default 1.0. */
    public static final RegistryObject<Attribute> KI_PURITY =
            register("ki_purity", 1.0D, 0.0D, 1000.0D);

    private ModAttributes() {
    }

    /**
     * Registers the deferred attributes and the player-modification
     * listener (mod bus).
     *
     * @param modBus the mod event bus
     */
    public static void register(IEventBus modBus) {
        ATTRIBUTES.register(modBus);
        modBus.addListener(ModAttributes::onEntityAttributeModification);
    }

    private static void onEntityAttributeModification(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, SPIRITUAL.get());
        event.add(EntityType.PLAYER, KI_DENSITY.get());
        event.add(EntityType.PLAYER, KI_PURITY.get());
    }

    private static RegistryObject<Attribute> register(String name, double default_,
                                                      double min, double max) {
        return ATTRIBUTES.register(name, () -> new RangedAttribute(
                "attribute.dragonminez_overhaul." + name, default_, min, max));
    }
}
//?}
