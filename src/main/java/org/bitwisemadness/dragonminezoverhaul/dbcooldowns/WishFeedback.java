//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The one sender for the wish flow's player-facing verdicts, so every
 * entry point - the wish guard, the ownership repair and the compat
 * layer's menu-open notice - answers with the same wording, gated by the
 * same {@code showCooldownMessage} switch.
 */
public final class WishFeedback {

    private WishFeedback() {
    }

    /**
     * Delivers a wish decision's verdict: the pending note while an
     * identity is not ready, the set's blocked text with the remaining
     * time while a timer runs, nothing otherwise.
     *
     * @param player the wisher to address
     * @param set the ball set the wish targets
     * @param decision the verdict to deliver
     */
    public static void send(ServerPlayer player, BallSet set,
            WishDecision decision) {
        if (!OverhaulConfig.showCooldownMessage()) {
            return;
        }
        if (decision.pending()) {
            player.sendSystemMessage(Component.translatable(CooldownKeys.PENDING));
            return;
        }
        if (decision.blocked()) {
            player.sendSystemMessage(Component.translatable(
                    CooldownKeys.blocked(set),
                    CooldownText.format(decision.remainingMillis())));
        }
    }
}
//?}
