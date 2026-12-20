//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.dbcooldowns;

import java.util.Optional;
import java.util.function.Supplier;

import com.dragonminez.common.dragonball.DragonDefinition;
import com.dragonminez.common.init.entities.dragon.DragonWishEntity;
import com.dragonminez.common.network.C2S.GrantWishC2S;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.BallSet;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.CharacterIdentity;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.CooldownKeys;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.CooldownText;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DbCooldowns;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishDecision;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishOwner;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishTicket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Guards the wish grant behind the wish cooldown (charter issue #36 step 2;
 * behavior absorbed clean-room from Better Dragon Ball Cooldowns 1.2.8).
 * DMZ enqueues its grant body through {@code enqueueWork}; the transaction
 * wrapper installed here consults the guard before that body runs and
 * rejects it with the set's blocked message while a timer is live, so a
 * blocked wish never reaches a grant and never starts a timer.
 *
 * <p>The spend is atomic: the wrapper opens a ticket (which writes nothing)
 * before the grant body runs, and commits it only when the body actually
 * reached {@code setGrantedWish(true)} - the commit point every native
 * check has already passed. A rejected selection therefore spends nothing,
 * and a multi-wish grant commits exactly one cooldown. The deferred
 * {@code setGrantedWish(true)} keeps the grant's observable order intact.</p>
 *
 * <p>The cooldown identity is the account tagged onto the dragon by
 * {@link WishOwner}, falling back to the sender for dragons this mod never
 * saw summoned. An unknown ball set (DragonMineZ 2.2.1 carries no
 * {@code super} set; the demon-realm set is untimed, matching the absorbed
 * mod) leaves the wish unguarded.</p>
 */
@Mixin(value = GrantWishC2S.class, remap = false)
public abstract class GrantWishGuardMixin {

    @Shadow
    @Final
    private int dragonEntityId;

    @Unique
    private Supplier<NetworkEvent.Context> overhaul$context;

    @Unique
    private DragonWishEntity overhaul$granted;

    @Unique
    private WishTicket overhaul$ticket;

    /**
     * Captures the network context so the wrapper can resolve the sender on
     * the main thread; {@code handle} reads it again there anyway.
     *
     * @param context the packet's network context supplier
     * @param ci the injection callback
     */
    @Inject(method = "handle", at = @At("HEAD"), remap = false)
    private void overhaul$captureContext(Supplier<NetworkEvent.Context> context,
            CallbackInfo ci) {
        this.overhaul$context = context;
    }

    /**
     * Wraps DMZ's enqueued grant body in the guard transaction.
     *
     * @param original the grant body DMZ enqueued
     * @return the guarded replacement to enqueue instead
     */
    @ModifyArg(method = "handle", at = @At(value = "INVOKE",
        target = "Lnet/minecraftforge/network/NetworkEvent$Context;enqueueWork(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;"),
        index = 0, remap = false)
    private Runnable overhaul$guardGrant(Runnable original) {
        Supplier<NetworkEvent.Context> context = this.overhaul$context;
        return () -> this.overhaul$runGuarded(context, original);
    }

    /**
     * Defers the grant's commit: the wrapper performs the stored call after
     * committing the ticket, keeping DMZ's own order of operations. Only the
     * true transition is held back; a false write passes through untouched.
     *
     * @param dragon the dragon the call was made on
     * @param granted the flag value DMZ wrote
     */
    @Redirect(method = "*", at = @At(value = "INVOKE",
        target = "Lcom/dragonminez/common/init/entities/dragon/DragonWishEntity;setGrantedWish(Z)V"),
        allow = 1, remap = false)
    private void overhaul$deferCommit(DragonWishEntity dragon, boolean granted) {
        if (granted) {
            this.overhaul$granted = dragon;
        } else {
            dragon.setGrantedWish(granted);
        }
    }

    @Unique
    private void overhaul$runGuarded(Supplier<NetworkEvent.Context> context,
            Runnable original) {
        NetworkEvent.Context network = context == null ? null : context.get();
        ServerPlayer sender = network == null ? null : network.getSender();
        if (sender == null) {
            original.run();
            return;
        }
        DbCooldowns service = DbCooldowns.getInstance();
        Entity found = sender.serverLevel().getEntity(this.dragonEntityId);
        if (service == null || !(found instanceof DragonWishEntity dragon)
                || dragon.isRemoved() || dragon.hasGrantedWish()
                || !dragon.getOwnerName().equals(sender.getName().getString())) {
            original.run();
            return;
        }

        // The tagged identity anchors the timer - the summoning character's
        // cooldown governs the dragon even after a switch; an unclaimed
        // dragon falls back to the sender's configured identity.
        DragonDefinition definition = dragon.getDragonDefinition();
        BallSet set = definition == null
                ? null : BallSet.fromSet(definition.getBallSetId());
        if (set == null) {
            original.run();
            return;
        }
        String claimed = WishOwner.claimedIdentity(dragon);
        WishDecision decision;
        if (claimed == null) {
            decision = service.checkWish(set, sender.getUUID());
        } else {
            Optional<CharacterIdentity.UuidSuffix> pinned = CharacterIdentity.parse(claimed);
            if (pinned.isEmpty()) {
                original.run();
                return;
            }
            decision = service.checkWish(set, pinned.get().uuid(), pinned.get().suffix());
        }
        if (decision.pending() || decision.blocked()) {
            this.overhaul$reject(sender, set, decision);
            return;
        }

        this.overhaul$ticket = decision.ticket();
        original.run();
        if (this.overhaul$granted != null) {
            this.overhaul$granted.setGrantedWish(true);
            service.commitWish(this.overhaul$ticket);
        }
    }

    @Unique
    private void overhaul$reject(ServerPlayer sender, BallSet set, WishDecision decision) {
        if (!OverhaulConfig.showCooldownMessage()) {
            return;
        }
        if (decision.pending()) {
            sender.sendSystemMessage(Component.translatable(CooldownKeys.PENDING));
            return;
        }
        sender.sendSystemMessage(Component.translatable(
                CooldownKeys.blocked(set),
                CooldownText.format(decision.remainingMillis())));
    }
}
//?}
