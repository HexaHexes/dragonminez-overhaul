//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.stats;

import com.dragonminez.common.stats.StatsData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.registries.RegistryObject;
import org.bitwisemadness.dragonminezoverhaul.init.ModAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The ki sub-stats reach DMZ's ki computations (overhaul issue #1,
 * WP2): **ki density** multiplies how much ki you hold
 * (`getMaxEnergy`) and how fast the pool refills
 * (`getEnergyRegenPerSecond`), **ki purity** multiplies how hard
 * each point hits (`getKiDamage`, the single base every ki attack,
 * entity and clash reads - plus `getMaxKiDamage` so the stats
 * display shows the same number combat uses) and the pool itself
 * (`getMaxEnergy`). Density never touches a damage number, purity
 * never touches the regen rate - each moves only its own numbers.
 * Both attributes default to 1.0, so stock behaviour holds until a
 * player's sub-stat moves. RETURN injections - the stock
 * computation runs first, we scale its result (no recursion, no
 * duplicated math).
 *
 * <p>Both pool injections scale by the whole pool factor
 * (density x purity): Mixin returns as soon as the first
 * cancellable RETURN handler cancels, so a handler carrying only
 * its own sub-stat would drop the other one the moment both have
 * moved. Each is therefore independently correct, whichever of
 * the two Mixin injects first.</p>
 */
@Mixin(value = StatsData.class, remap = false)
public final class KiSubStatMixin {

    private KiSubStatMixin() {
    }

    @Inject(method = "getMaxEnergy", at = @At("RETURN"), cancellable = true)
    private void cultivation$densityOnKiAmount(CallbackInfoReturnable<Float> cir) {
        double factor = poolFactor((StatsData) (Object) this);
        if (factor != 1.0D) {
            cir.setReturnValue((float) (cir.getReturnValue() * factor));
        }
    }

    @Inject(method = "getMaxEnergy", at = @At("RETURN"), cancellable = true)
    private void cultivation$purityOnKiAmount(CallbackInfoReturnable<Float> cir) {
        double factor = poolFactor((StatsData) (Object) this);
        if (factor != 1.0D) {
            cir.setReturnValue((float) (cir.getReturnValue() * factor));
        }
    }

    @Inject(method = "getEnergyRegenPerSecond(Z)D", at = @At("RETURN"),
            cancellable = true)
    private void cultivation$densityOnKiRegen(CallbackInfoReturnable<Double> cir) {
        double factor = factor((StatsData) (Object) this, ModAttributes.KI_DENSITY);
        if (factor != 1.0D) {
            cir.setReturnValue(cir.getReturnValue() * factor);
        }
    }

    @Inject(method = "getKiDamage", at = @At("RETURN"), cancellable = true)
    private void cultivation$purityOnKiDamage(CallbackInfoReturnable<Double> cir) {
        double factor = factor((StatsData) (Object) this, ModAttributes.KI_PURITY);
        if (factor != 1.0D) {
            cir.setReturnValue(cir.getReturnValue() * factor);
        }
    }

    @Inject(method = "getMaxKiDamage", at = @At("RETURN"), cancellable = true)
    private void cultivation$purityOnMaxKiDamage(CallbackInfoReturnable<Double> cir) {
        double factor = factor((StatsData) (Object) this, ModAttributes.KI_PURITY);
        if (factor != 1.0D) {
            cir.setReturnValue(cir.getReturnValue() * factor);
        }
    }

    /**
     * The pool factor: both sub-stats scale {@code getMaxEnergy},
     * and Mixin only ever lets the first cancellable RETURN handler
     * through, so each pool handler applies the whole product
     * rather than just its own sub-stat.
     *
     * @param data the stats being read
     * @return density x purity, or 1.0 while both sit at stock
     */
    private static double poolFactor(StatsData data) {
        return factor(data, ModAttributes.KI_DENSITY)
                * factor(data, ModAttributes.KI_PURITY);
    }

    private static double factor(StatsData data, RegistryObject<Attribute> attribute) {
        Player player = data.getPlayer();
        if (player == null) {
            return 1.0D;
        }
        AttributeInstance instance = player.getAttribute(attribute.get());
        if (instance == null) {
            return 1.0D;
        }
        double value = instance.getValue();
        return Double.isFinite(value) && value > 0.0D ? value : 1.0D;
    }
}
//?}
