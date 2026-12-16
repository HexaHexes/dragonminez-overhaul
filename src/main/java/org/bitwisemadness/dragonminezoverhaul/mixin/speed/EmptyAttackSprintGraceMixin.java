//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.speed;

import com.dragonminez.common.network.C2S.CombatAttackRequestC2S;
import net.minecraft.server.level.ServerPlayer;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedRevampEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Empty-attack sprint grace (overhaul issue #1 WP2b): DMZ's attack
 * request records an empty swing as an 8-tick grace so the server ramp
 * keeps building while the client corrects its sprint state, and drops
 * the grace the moment the swing connects. Design derived from
 * DragonMineZ-Overhaul by Lirou Mage (GPL-3.0) - see CREDITS.txt.
 *
 * <p>The target is DragonMineZ's own class ({@code remap = false}),
 * the handler mirrors the target's static shape, and nothing is
 * cancelled - the attack request itself proceeds untouched.</p>
 */
@Mixin(value = CombatAttackRequestC2S.class, remap = false)
public abstract class EmptyAttackSprintGraceMixin {

    private EmptyAttackSprintGraceMixin() {
    }

    @Inject(method = "processAttackRequest", at = @At("HEAD"))
    private static void cultivation$trackAttackGrace(ServerPlayer player,
                                                     CombatAttackRequestC2S request,
                                                     CallbackInfo ci) {
        SpeedRevampEvents.markAttackGrace(player, request.getEntityIds().length == 0);
    }
}
//?}
