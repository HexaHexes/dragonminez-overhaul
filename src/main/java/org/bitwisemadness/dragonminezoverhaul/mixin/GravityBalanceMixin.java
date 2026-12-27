//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import com.dragonminez.common.config.GeneralServerConfig;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BalanceFixes;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.OverhaulConfigAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The gravity balance fix (charter issue #42, step 3; behaviour absorbed
 * clean-room from the Battle Power TP Multiplier's shipped bytecode): the
 * machine limit inside DragonMineZ's gravity logic reads the balance
 * reference instead of the actual stat maximum, so gravity training keeps
 * its shape for players whose stats run past the stock cap.
 *
 * <p>The two call sites are DragonMineZ's own resistance and
 * gravity-room-relief lambdas inside {@code GravityLogic} - synthetic
 * names, hence the string targets and the {@code require = 2} pair:
 * a DragonMineZ update that renumbers the lambdas degrades this fix
 * silently rather than failing the boot.</p>
 */
@Mixin(value = com.dragonminez.server.util.GravityLogic.class, remap = false)
public abstract class GravityBalanceMixin {

    /**
     * Reads the stat maximum through the balance reference.
     *
     * @param gameplay DragonMineZ's gameplay config
     * @return the reference level, or the stock maximum when off
     */
    @Redirect(method = {"lambda$getResistance$0",
            "lambda$getGravityRoomReliefFraction$1"},
            at = @At(value = "INVOKE", target =
                    "Lcom/dragonminez/common/config/GeneralServerConfig$GameplayConfig;"
                            + "getMaxValue()Ljava/lang/Integer;"),
            remap = false, require = 2, allow = 1)
    private static Integer overhaul$gravityReference(
            GeneralServerConfig.GameplayConfig gameplay) {
        if (BalanceFixes.active(
                OverhaulConfigAccess::fixGravityScaling)) {
            return OverhaulConfigAccess.balanceReferenceLevel();
        }
        return gameplay.getMaxValue();
    }
}
//?}
