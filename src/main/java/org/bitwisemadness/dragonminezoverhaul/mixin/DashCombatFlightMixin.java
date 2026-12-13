//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin;

import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Status;
import com.dragonminez.server.events.players.combat.DashHandler;
import net.minecraft.server.level.ServerPlayer;
import org.bitwisemadness.dragonminezoverhaul.speed.CombatFlightDash;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The combat-flight double dash hooks (overhaul issue #1 WP2e): the
 * server dash lambda gets three seams - a HEAD gate that consumes
 * double-tap input through {@link CombatFlightDash} (design derived
 * from DragonMineZ-Overhaul by Lirou Mage, GPL-3.0 - see CREDITS.txt),
 * a flight-mode redirect so combat-flight players pass the stock dash
 * check, and a post-grant notify that signals the client impulse.
 * Common array: the target class is server-side and never loads on a
 * client-only context.
 */
@Mixin(value = DashHandler.class, remap = false)
public final class DashCombatFlightMixin {

    private DashCombatFlightMixin() {
    }

    @Inject(method = "lambda$handleDash$0", at = @At("HEAD"), cancellable = true)
    private static void cultivation$doubleDash(ServerPlayer player, boolean doubleDash,
                                               float zInput, float xInput,
                                               StatsData data, CallbackInfo ci) {
        if (doubleDash && CombatFlightDash.tryDoubleDash(player, zInput, xInput, data)) {
            ci.cancel();
        }
    }

    // Combat-flight players pass the stock flight-mode check: their
    // single dashes run through the normal path (the HEAD gate above
    // owns the double).
    @Redirect(method = "lambda$handleDash$0", remap = false, at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/character/Status;getFlightMode()I"))
    private static int cultivation$allowCombatFlightDash(Status status) {
        return Status.FLIGHT_SEARCH;
    }

    // Every successful dash ends in a StatsSyncS2C - combat-flight
    // dashes additionally signal the client impulse (the notify
    // re-checks the state itself).
    @Inject(method = "lambda$handleDash$0", remap = false, at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/common/network/S2C/StatsSyncS2C;<init>(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private static void cultivation$notifyDashImpulse(ServerPlayer player,
                                                      boolean doubleDash,
                                                      float zInput, float xInput,
                                                      StatsData data, CallbackInfo ci) {
        CombatFlightDash.notifyClientImpulse(player, xInput, zInput, data);
    }
}
//?}
