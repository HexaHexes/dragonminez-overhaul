//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat.bdb;

import com.dragonminez.common.dragonball.DragonDefinition;
import com.dragonminez.common.init.entities.dragon.DragonWishEntity;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.BallSet;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.CharacterIdentity;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DbCooldowns;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishDecision;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishFeedback;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishOwner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Surfaces the wish verdict when a Better Dragon Balls wish session
 * opens (charter issue #36 step 4, issue #40). BDB wraps the wish flow
 * in a server-side menu: the player right-clicks their dragon, BDB
 * snapshots the binding and opens the confirmation session, and only
 * the later confirm packet reaches the wish guard - so without this
 * mixin a blocked wish stays silent until the player has picked a
 * selection and confirmed it. Injecting beside BDB's own
 * {@code MenuConfirmations.opened} call delivers the same verdict the
 * guard will enforce, at the moment the session opens.
 *
 * <p>This mixin is the payload of the plugin-gated compat config: it
 * applies only when Better Dragon Balls is on the classpath ({@link
 * org.bitwisemadness.dragonminezoverhaul.mixin.compat.BdbCompatPlugin}),
 * targets the BDB class by name - {@code @Pseudo}, since BDB is on no
 * maven and never rides the compile classpath - and copies no code from
 * it; the injection point was read from BDB 1.2.0's bytecode. The spend
 * rules themselves need no BDB mixin: the guard's deferred commit already
 * spends exactly one cooldown per confirmed session and nothing for a
 * selection BDB rejects, because every rejection path leaves the grant
 * body before its {@code setGrantedWish(true)}.</p>
 */
@Pseudo
@Mixin(targets = "de.batuhan.dmzbetterballs.custom.WishMenuBinding",
        remap = false)
public abstract class WishMenuNoticeMixin {

    /**
     * Announces the cooldown verdict beside BDB's session open.
     *
     * @param event the dragon interaction that is opening the session
     * @param ci the injection callback
     */
    @Inject(method = "interact", at = @At(value = "INVOKE", target =
            "Lde/batuhan/dmzbetterballs/custom/MenuConfirmations;opened("
                    + "Lnet/minecraft/server/level/ServerPlayer;"
                    + "Lcom/dragonminez/common/init/entities/dragon/DragonWishEntity;"
                    + "Lde/batuhan/dmzbetterballs/custom/WishMenuBinding;)V"),
            remap = false)
    private static void overhaul$notice(PlayerInteractEvent.EntityInteract event,
            CallbackInfo ci) {
        if (!org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig
                .dbCooldownsEnabled()
                || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof DragonWishEntity dragon)
                || dragon.isRemoved() || dragon.hasGrantedWish()
                || !dragon.getOwnerName().equals(player.getName().getString())) {
            return;
        }
        DbCooldowns service = DbCooldowns.getInstance();
        DragonDefinition definition = dragon.getDragonDefinition();
        BallSet set = definition == null
                ? null : BallSet.fromSet(definition.getBallSetId());
        if (service == null || set == null) {
            return;
        }
        // The same identity the guard consults at confirm time: the
        // dragon's claim, falling back to the interacting account.
        String claimed = WishOwner.claimedIdentity(dragon);
        WishDecision decision;
        if (claimed == null) {
            decision = service.checkWish(set, player.getUUID());
        } else {
            Optional<CharacterIdentity.UuidSuffix> pinned =
                    CharacterIdentity.parse(claimed);
            if (pinned.isEmpty()) {
                return;
            }
            decision = service.checkWish(set, pinned.get().uuid(),
                    pinned.get().suffix());
        }
        if (decision.pending() || decision.blocked()) {
            WishFeedback.send(player, set, decision);
        }
    }
}
//?}
