//? if forge {
package org.bitwisemadness.dragonminezoverhaul.growth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The additive-modifier discipline (cultivation#4's design constraints,
 * the write primitive behind overhaul#1 WP3): gains land as permanent
 * {@code ADDITION} modifiers with a stable identity, never as base
 * writes.
 *
 * <p>Two rules the discipline encodes:</p>
 * <ul>
 * <li><b>Never overwrite a base another system owns</b> - DMZ derives
 * health from battle power and lore recalibrates the same values, so our
 * gain must compose with theirs instead of replacing anything.</li>
 * <li><b>Stable identity</b> - the modifier's UUID derives from the
 * source label plus the attribute's registry name, so re-applying the
 * same source <i>accumulates</i> into one modifier instead of stacking
 * duplicates or throwing on a repeated UUID.</li>
 * </ul>
 */
public final class AttributeWrites {

    private AttributeWrites() {
    }

    /**
     * Adds a gain to an attribute as an accumulating additive modifier.
     *
     * @param instance the attribute to write (null = nothing to do)
     * @param source the stable source label (e.g. our breakthrough id)
     * @param amount the amount to add this time
     */
    public static void addGain(AttributeInstance instance, String source,
                               double amount) {
        if (instance == null || amount == 0.0D || source == null) {
            return;
        }
        String registryName = String.valueOf(
                ForgeRegistries.ATTRIBUTES.getKey(instance.getAttribute()));
        UUID id = UUID.nameUUIDFromBytes(
                (source + '|' + registryName).getBytes(StandardCharsets.UTF_8));
        AttributeModifier existing = instance.getModifier(id);
        double total = amount + (existing == null ? 0.0D : existing.getAmount());
        if (existing != null) {
            instance.removeModifier(id);
        }
        instance.addPermanentModifier(new AttributeModifier(id, source, total,
                AttributeModifier.Operation.ADDITION));
    }

    /**
     * @param instance the attribute to read (null = no gain)
     * @param source the same label the gain was written with
     * @return the accumulated amount this source has written (0 when none)
     */
    public static double gainAmount(AttributeInstance instance, String source) {
        if (instance == null || source == null) {
            return 0.0D;
        }
        String registryName = String.valueOf(
                ForgeRegistries.ATTRIBUTES.getKey(instance.getAttribute()));
        UUID id = UUID.nameUUIDFromBytes(
                (source + '|' + registryName).getBytes(StandardCharsets.UTF_8));
        AttributeModifier existing = instance.getModifier(id);
        return existing == null ? 0.0D : existing.getAmount();
    }
}
//?}
