//? if forge {
package org.bitwisemadness.dragonminezoverhaul.growth;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.registries.ForgeRegistries;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.util.NoCapCurve;

/**
 * Breakthrough gains (overhaul#1 WP3): the API cultivation calls when a
 * realm ladder advances. Each track's configured amounts pass through
 * {@link NoCapCurve} - the higher the attribute already is, the smaller
 * the step, never a cap - and land through {@link AttributeWrites}'s
 * additive-modifier discipline (DMZ owns the health base; we compose).
 *
 * <p>The track ids are the cross-repo contract with cultivation's realm
 * ladders ({@code physical} / {@code energy} / {@code spiritual}); an
 * unknown id logs once and skips (decision 9's log-and-skip). Every
 * amount is a config knob in {@code [breakthrough.*]}, and DMZ's ki
 * attributes are looked up by id so a DMZ without them degrades to a
 * logged skip instead of a crash. Ordinary attributes land as additive
 * modifiers; DMZ's main stats ({@code ki_power}) accumulate onto their
 * base instead, because that is the only value DMZ reads - see
 * {@link AttributeWrites}.</p>
 */
public final class BreakthroughGains {

    /** The modifier source label (stable - it keys the modifier UUID). */
    public static final String SOURCE = "dragonminez_overhaul_breakthrough";

    private static final ResourceLocation MAX_ENERGY =
            new ResourceLocation("dragonminez", "max_energy");
    private static final ResourceLocation KI_POWER =
            new ResourceLocation("dragonminez", "ki_power");

    /** Tracks and attribute ids already reported missing (log once). */
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

    private BreakthroughGains() {
    }

    /**
     * Applies this breakthrough's configured gains for one ladder track.
     *
     * @param entity the breakthrough's holder
     * @param trackId {@code physical} / {@code energy} / {@code spiritual}
     */
    public static void apply(LivingEntity entity, String trackId) {
        if (entity == null) {
            return;
        }
        double exponent = OverhaulConfig.breakthroughCurveExponent();
        double knee = OverhaulConfig.breakthroughCurveKnee();
        String track = trackId == null ? "" : trackId;
        switch (track) {
            case "physical" -> {
                write(entity, Attributes.MAX_HEALTH,
                        OverhaulConfig.breakthroughHealth(), exponent, knee);
                write(entity, Attributes.ARMOR,
                        OverhaulConfig.breakthroughArmor(), exponent, knee);
                write(entity, Attributes.MOVEMENT_SPEED,
                        OverhaulConfig.breakthroughSpeed(), exponent, knee);
                write(entity, Attributes.ATTACK_DAMAGE,
                        OverhaulConfig.breakthroughDamage(), exponent, knee);
            }
            case "energy" -> {
                write(entity, lookup(MAX_ENERGY),
                        OverhaulConfig.breakthroughKi(), exponent, knee);
                // PWR is a DMZ main stat read from its base value only,
                // so this one accumulates onto the base - a modifier
                // gain would never reach damage, BP or the stats screen.
                writeBase(entity, lookup(KI_POWER),
                        OverhaulConfig.breakthroughKiPower(), exponent, knee);
            }
            case "spiritual" -> {
                // No attribute: spiritual gains ARE the ladder rungs
                // (owner ruling) - cultivation advances the realm and
                // M4's effects read realm and grade, never a live value.
            }
            default -> reportOnce("track:" + track,
                    "Unknown breakthrough track '{}' - gains skipped"
                            + " (physical/energy/spiritual are the contract).", track);
        }
    }

    /**
     * Curves one configured amount by the attribute's current value and
     * writes it through the additive-modifier discipline.
     */
    private static void write(LivingEntity entity, Attribute attribute,
                              double base, double exponent, double knee) {
        if (attribute == null || base <= 0.0D) {
            return;
        }
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            reportOnce("missing:" + attribute,
                    "Attribute {} is missing on this entity - breakthrough"
                            + " gain skipped.", attribute);
            return;
        }
        double delta = NoCapCurve.apply(base, instance.getValue(), exponent, knee);
        if (delta > 0.0D) {
            AttributeWrites.addGain(instance, SOURCE, delta);
        }
    }

    /**
     * The main-stat path: curves the amount against the attribute's
     * <b>base value</b> and accumulates it there. DMZ reads its main
     * stats ({@code ki_power} above all - ki damage, battle power and
     * the stats screen all round the base) through base-only helpers,
     * so a modifier gain would exist but never show.
     */
    private static void writeBase(LivingEntity entity, Attribute attribute,
                                  double base, double exponent, double knee) {
        if (attribute == null || base <= 0.0D) {
            return;
        }
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            reportOnce("missing:" + attribute,
                    "Attribute {} is missing on this entity - breakthrough"
                            + " gain skipped.", attribute);
            return;
        }
        double delta = NoCapCurve.apply(base, instance.getBaseValue(),
                exponent, knee);
        if (delta > 0.0D) {
            AttributeWrites.addGainToBase(instance, delta);
        }
    }

    private static Attribute lookup(ResourceLocation id) {
        return ForgeRegistries.ATTRIBUTES.getValue(id);
    }

    private static void reportOnce(String key, String message, Object... args) {
        if (REPORTED.add(key)) {
            DragonMineZOverhaul.LOGGER.info(message, args);
        }
    }
}
//?}
