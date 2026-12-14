//? if forge {
package org.bitwisemadness.dragonminezoverhaul.growth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The write primitive behind overhaul#1 WP3: gains land through one of
 * two disciplines, chosen by how DMZ reads the attribute.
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
 *
 * <p>Ordinary attributes (vanilla ones and DMZ's secondary numbers like
 * {@code ki_damage}) are read through {@code getValue()}, so
 * {@link #addGain} composes as a modifier. DMZ's <b>main stats</b>
 * ({@code ki_power} and friends) are a documented exception: every
 * consumer - the damage formula, the battle power curve, the stats
 * screen - reads them through {@code Stats.getKiPower()}-style helpers
 * that round the <i>base value</i> only, so a modifier would be
 * invisible; those go through {@link #addGainToBase}, which accumulates
 * onto whatever base exists (never absolute - DMZ's own allocation, NBT
 * persistence and capsules all compose with it, and the deliberate
 * respec flows reset everything together).</p>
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
     * Adds a gain to an attribute's <b>base value</b> - the path DMZ's
     * main stats are actually read through (see the class doc for why
     * modifiers are invisible there).
     *
     * <p>Accumulation, never absolute: the current base is read and
     * increased, so DMZ's allocation ({@code addKiPower}), its NBT
     * save/load and stat capsules all compose with the gain. No modifier
     * identity applies to a base write - re-application simply adds
     * again, exactly like DMZ's own stat increases.</p>
     *
     * @param instance the attribute to write (null = nothing to do)
     * @param amount the amount to add this time
     */
    public static void addGainToBase(AttributeInstance instance, double amount) {
        if (instance == null || amount <= 0.0D || Double.isNaN(amount)) {
            return;
        }
        double current = instance.getBaseValue();
        instance.setBaseValue(current + amount);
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
