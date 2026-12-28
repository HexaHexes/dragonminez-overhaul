//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import com.dragonminez.common.config.GeneralServerConfig.GameplayConfig;
import com.dragonminez.server.util.GravityLogic;
import org.bitwisemadness.dragonminezoverhaul.balance.BalanceReference;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The gravity fix of the balance-fix suite (charter issue #42 step 3):
 * both places DragonMineZ's gravity maths divide by the configured stat
 * maximum take the balance reference instead. The switch is read inside
 * the redirect, so an off config hands back DragonMineZ's own number.
 *
 * <p>Two lambda methods, one call site each - hence {@code require = 2}.
 * A DragonMineZ update that renames them fails the load loudly rather
 * than quietly shipping half a fix.</p>
 */
@Mixin(value = GravityLogic.class, remap = false)
public abstract class BalanceGravityMixin {

    /**
     * Swaps the configured maximum for the balance reference in the
     * resistance divisor and the room-relief divisor.
     *
     * @param config DragonMineZ's gameplay config
     * @return the limit the gravity maths divides by
     */
    @Redirect(method = {"lambda$getResistance$0",
            "lambda$getGravityRoomReliefFraction$1"}, at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/common/config/GeneralServerConfig"
                    + "$GameplayConfig;getMaxValue()Ljava/lang/Integer;"),
            require = 2, remap = false)
    private static Integer overhaul$gravityReference(GameplayConfig config) {
        return BalanceReference.gravityLimit(
                OverhaulConfig.balanceFixGravity(),
                BalanceReference::referenceLevel, config.getMaxValue());
    }
}
//?}
