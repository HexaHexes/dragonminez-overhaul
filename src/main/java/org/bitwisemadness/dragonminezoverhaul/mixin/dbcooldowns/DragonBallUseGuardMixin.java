//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.dbcooldowns;

import com.dragonminez.common.init.block.custom.DragonBallBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.BallSet;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.CooldownKeys;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.CooldownText;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DbCooldowns;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishDecision;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops the summon while the clicker's cooldown runs (charter issue #36
 * step 2; behavior absorbed clean-room from Better Dragon Ball Cooldowns
 * 1.2.8): an assembled altar whose wish would be rejected does not eat its
 * seven balls. Without the guard the dragon would rise and only the grant
 * would be refused, leaving the player to re-gather the whole set.
 *
 * <p>The guard reads the clicker's own timer - the dragon does not exist
 * yet, so there is no ownership tag to consult. A free clicker is
 * untouched. The target is DMZ's override of the vanilla {@code use}, so
 * unlike this mod's other DMZ mixins it is not pinned with
 * {@code remap = false}: the named name is written here and the refmap
 * maps it to the SRG name the shipped DMZ jar runs under, the one place
 * this config's refmap exists for - which is also why the {@code @Mixin}
 * annotation itself stays on default remap: on {@code remap = false} the
 * processor writes no entries at all.</p>
 */
@Mixin(DragonBallBlock.class)
public abstract class DragonBallUseGuardMixin {

    @Shadow(remap = false)
    @Final
    private String ballSetId;

    /**
     * Cancels the summon for a clicker on cooldown, after telling them how
     * long is left.
     *
     * @param state the block state
     * @param level the level the ball sits in
     * @param pos the ball's position
     * @param player the clicking player
     * @param hand the hand used
     * @param hit the hit result
     * @param cir the return callback, set to FAIL when blocked
     */
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void overhaul$blockDuringCooldown(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (level.isClientSide) {
            return;
        }
        DbCooldowns service = DbCooldowns.getInstance();
        BallSet set = BallSet.fromSet(this.ballSetId);
        if (service == null || set == null) {
            return;
        }
        WishDecision decision = service.checkWish(set, player.getUUID());
        if (!decision.pending() && !decision.blocked()) {
            return;
        }
        if (OverhaulConfig.showCooldownMessage()) {
            if (decision.pending()) {
                player.sendSystemMessage(Component.translatable(CooldownKeys.PENDING));
            } else {
                player.sendSystemMessage(Component.translatable(
                        CooldownKeys.blocked(set),
                        CooldownText.format(decision.remainingMillis())));
            }
        }
        cir.setReturnValue(InteractionResult.FAIL);
    }
}
//?}
