//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.BallSet;
import org.bitwisemadness.dragonminezoverhaul.network.CooldownSyncS2C;

/**
 * The client's mirror of the wish cooldown clocks (issue #49, the
 * owner-directed dormant ball visual): per ball set, the ticks left on
 * this viewer's timer, arriving through {@link CooldownSyncS2C} and
 * counted down one tick at a time between syncs. This is the single
 * source the dormant render branch consults - the render never reads
 * anything else, and a player whose timer is not running sees the balls
 * exactly as DragonMineZ draws them.
 */
@Mod.EventBusSubscriber(modid = DragonMineZOverhaul.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DormantState {

    /** Ticks per second - the sync's seconds become a client countdown. */
    private static final int TICKS_PER_SECOND = 20;

    // One clock per timed set, touched only from the client thread - the
    // packet's apply is enqueued there, the tick loop and the render loop
    // are that thread, and logout fires on it too.
    private static long earthRemaining;
    private static long namekRemaining;
    private static long superRemaining;

    private DormantState() {
    }

    /**
     * Applies one sync packet's verdicts.
     *
     * @param packet the server's per-set clocks
     */
    public static void apply(CooldownSyncS2C packet) {
        earthRemaining = ticks(packet.earthActive(), packet.earthRemaining());
        namekRemaining = ticks(packet.namekActive(), packet.namekRemaining());
        superRemaining = ticks(packet.superActive(), packet.superRemaining());
    }

    /**
     * Counts the client clocks down one tick; the periodic server sync
     * corrects any drift.
     *
     * @param event the client tick
     */
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        earthRemaining = Math.max(0L, earthRemaining - 1L);
        namekRemaining = Math.max(0L, namekRemaining - 1L);
        superRemaining = Math.max(0L, superRemaining - 1L);
    }

    /**
     * Clears the mirror on logout - a stale clock must never outlive the
     * session it was synced for.
     *
     * @param event the logout event
     */
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    /** Clears every set's mirror. */
    public static void clear() {
        earthRemaining = 0L;
        namekRemaining = 0L;
        superRemaining = 0L;
    }

    /**
     * The dormant decision: the ball set's blocks draw as dormant for this
     * viewer while this viewer's timer for that set runs and the knob is
     * on. Never authoritative - a wish during the cooldown still reaches
     * the server and is refused there.
     *
     * @param ballSetId the block's ball set id, as the block entity reads it
     * @return whether this viewer sees the set's balls dormant
     */
    public static boolean isDormant(String ballSetId) {
        return dormant(ballSetId, remaining(ballSetId),
                OverhaulConfig.dormantVisual());
    }

    /**
     * The pure decision the mixin branch consults, explicit in its inputs
     * so the suite can pin every branch.
     *
     * @param ballSetId the block's ball set id
     * @param remainingTicks the viewer's remaining ticks for that set
     * @param knobEnabled the {@code dormantVisual} knob
     * @return whether the set's balls draw dormant
     */
    public static boolean dormant(String ballSetId, long remainingTicks,
            boolean knobEnabled) {
        if (!knobEnabled || remainingTicks <= 0L) {
            return false;
        }
        BallSet set = BallSet.fromSet(ballSetId);
        return set == BallSet.EARTH || set == BallSet.NAMEK
                || set == BallSet.SUPER;
    }

    private static long remaining(String ballSetId) {
        BallSet set = BallSet.fromSet(ballSetId);
        if (set == BallSet.EARTH) {
            return earthRemaining;
        }
        if (set == BallSet.NAMEK) {
            return namekRemaining;
        }
        if (set == BallSet.SUPER) {
            return superRemaining;
        }
        return 0L;
    }

    private static long ticks(boolean active, int seconds) {
        return active ? Math.max(1L, seconds * (long) TICKS_PER_SECOND) : 0L;
    }
}
//?}
