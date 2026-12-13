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
 * (`getMaxEnergy`) and **ki purity** multiplies how hard each point
 * hits (`getKiDamage`, the single base every ki attack, entity and
 * clash reads - plus `getMaxKiDamage` so the stats display shows the
 * same number combat uses). Each moves only its own number: density
 * never touches damage, purity never touches the pool. Both attributes
 * default to 1.0, so stock behaviour holds until a player's sub-stat
 * moves. RETURN injections - the stock computation runs first, we
 * scale its result (no recursion, no duplicated math).
 */
@Mixin(value = StatsData.class, remap = false)
public final class KiSubStatMixin {

    private KiSubStatMixin() {
    }

    @Inject(method = "getMaxEnergy", at = @At("RETURN"), cancellable = true)
    private void cultivation$densityOnKiAmount(CallbackInfoReturnable<Float> cir) {
        double factor = factor((StatsData) (Object) this, ModAttributes.KI_DENSITY);
        if (factor != 1.0D) {
            cir.setReturnValue((float) (cir.getReturnValue() * factor));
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
