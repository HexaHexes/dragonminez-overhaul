//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpView;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The wish-cooldown service: it owns the playtime reference, gates every
 * store access on the {@code dbCooldowns} switch, exposes the two entry
 * points the wish flow calls (charter issue #36 step 1) and, from step 2,
 * the guard and commit points the wish mixins call.
 *
 * <p>Listeners are instance methods registered once from the mod
 * constructor, which also installs the instance the mixins consult. The
 * store seam keeps a disabled feature from touching anything: an
 * unresolvable store reads as free and writes nothing.</p>
 */
public final class DbCooldowns {

    /** How often a dirty store is flushed to disk, in server ticks. */
    private static final int FLUSH_INTERVAL_TICKS = 200;

    /** The instance the mixin entry points consult; null until installed. */
    private static DbCooldowns instance;

    private final CooldownDataAccess access;
    private final PlaytimeClocks playtime;
    private final LongSupplier wallClock;
    private final ProfileSource profiles;

    private int ticks;

    /**
     * @param access the store seam; see {@link OverworldCooldownData}
     */
    public DbCooldowns(CooldownDataAccess access) {
        this(access, CharacterIdentity.SOURCE);
    }

    /**
     * Overload for callers that pin the identity source - the gametest
     * harness pins the account path so its random players resolve keys
     * instead of pending on a character they will never have.
     *
     * @param access the store seam; see {@link OverworldCooldownData}
     * @param profiles the identity source every key consults
     */
    public DbCooldowns(CooldownDataAccess access, ProfileSource profiles) {
        this(access, new PlaytimeClocks(System::nanoTime), System::currentTimeMillis,
                profiles);
    }

    /**
     * Creates the service and installs it as the instance the wish mixins
     * consult. The mod constructor's way of wiring; tests construct
     * directly instead and leave the installed instance alone.
     *
     * @param access the store seam; see {@link OverworldCooldownData}
     * @return the installed service
     */
    public static DbCooldowns install(CooldownDataAccess access) {
        DbCooldowns service = new DbCooldowns(access);
        instance = service;
        return service;
    }

    /**
     * The service the wish mixins consult.
     *
     * @return the installed service, or null before the mod has constructed
     */
    public static DbCooldowns getInstance() {
        return instance;
    }

    DbCooldowns(CooldownDataAccess access, PlaytimeClocks playtime,
                LongSupplier wallClock, ProfileSource profiles) {
        this.access = access;
        this.playtime = playtime;
        this.wallClock = wallClock;
        this.profiles = profiles;
    }

    /**
     * Starts this account's timer for a set, unless one is already running.
     * Does nothing at all while the feature is off.
     *
     * @param set the ball set that was wished on
     * @param player the account that wished
     */
    public void startCooldown(BallSet set, UUID player) {
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        long now = wallClock.getAsLong();
        String key = data.key(set, player, identity(), profiles);
        data.begin(key, now, data.duration(set, set.durationMillis()));
    }

    /**
     * Time left before this account may wish on a set again.
     *
     * @param set the ball set to check
     * @param player the account asking
     * @return milliseconds remaining, 0 when the feature is off or free
     */
    public long remaining(BallSet set, UUID player) {
        CooldownData data = access.get();
        if (data == null) {
            return 0L;
        }
        return data.remainingActive(set, player, identity(), profiles, wallClock.getAsLong());
    }

    /**
     * Decides one wish: blocked with the time left, pending on a character
     * that is not ready, ready to spend the carried ticket, or untimed when
     * this mod does not time the wish (feature off, set unknown).
     *
     * <p>The decision writes nothing - the ticket is a plan, not a spend -
     * so a caller that never commits it leaves no trace.</p>
     *
     * @param set the ball set the wish targets, may be unknown
     * @param wisher the account the cooldown belongs to
     * @return the verdict
     */
    public WishDecision checkWish(BallSet set, UUID wisher) {
        return checkWish(set, wisher, null);
    }

    /**
     * Decides one wish for a pinned identity - the ownership tag's answer,
     * so the dragon's summoning character is the timer consulted even after
     * a switch. A null suffix consults the configured source normally.
     *
     * @param set the ball set the wish targets, may be unknown
     * @param wisher the account the cooldown belongs to
     * @param pinnedSuffix a character suffix to key under instead of the
     *     configured source's current answer, or null to resolve normally
     * @return the verdict
     */
    public WishDecision checkWish(BallSet set, UUID wisher, String pinnedSuffix) {
        CooldownData data = access.get();
        if (set == null || data == null) {
            return WishDecision.untimed();
        }
        ProfileSource source = pinnedSuffix == null
                ? this.profiles : (identity, player) -> pinnedSuffix;
        try {
            String key = data.key(set, wisher, identity(), source);
            long remaining = data.remainingActive(set, wisher, identity(), source,
                    wallClock.getAsLong());
            if (remaining > 0L) {
                return WishDecision.blocked(remaining);
            }
            return WishDecision.ready(new WishTicket(set, key));
        } catch (IllegalStateException notReady) {
            return WishDecision.pendingVerdict();
        }
    }

    /**
     * Spends a granted wish's ticket: starts the timer now and writes the
     * store out at once, so a crash cannot refund a wish that was granted.
     * A null ticket (a wish this mod does not time) and an already-running
     * timer are no-ops, which is what keeps a rejected or duplicate grant
     * from spending anything.
     *
     * @param ticket the pending spend, or null for an untimed wish
     */
    public void commitWish(WishTicket ticket) {
        if (ticket == null) {
            return;
        }
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        data.begin(ticket.key(), wallClock.getAsLong(),
                data.duration(ticket.set(), ticket.set().durationMillis()));
        access.flush();
        DormantSync.syncAll();
    }

    /**
     * Server tick: bank playtime, flush a dirty store now and then, and
     * keep the dormant visual's clocks fresh on the periodic heartbeat.
     */
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        CooldownData data = access.get();
        playtime.tick(data);
        ticks++;
        if (ticks % FLUSH_INTERVAL_TICKS == 0 && data != null && data.isDirty()) {
            access.flush();
        }
        if (ticks % Math.max(1, OverhaulConfig.dbSyncIntervalTicks()) == 0) {
            DormantSync.syncAll();
        }
    }

    /** Joins: the account starts counting from the next span. */
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            playtime.login(player.getUUID());
            DormantSync.sync(player);
            BpView.send(player);
        }
    }

    /** Leaves: bank the span up to this moment, then stop counting. */
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        playtime.tick(access.get());
        playtime.logout(player.getUUID());
    }

    /** Shutting down: bank the final span and write everything out. */
    public void onServerStopping(ServerStoppingEvent event) {
        CooldownData data = access.get();
        playtime.tick(data);
        if (data != null) {
            access.flush();
        }
    }

    private static Identity identity() {
        return Identity.parse(OverhaulConfig.personalCooldownScope());
    }

    // ---- Command surface (charter issue #36 step 3) -----------------------

    /**
     * Time left for one account, for the command feedback.
     *
     * @param set the ball set asked about
     * @param player the account to read
     * @return milliseconds remaining, 0 when free
     */
    public long remainingFor(BallSet set, UUID player) {
        return remaining(set, player);
    }

    /**
     * Manually starts an account's timer for a set at a chosen duration
     * (the cooldown set command), writing the store out at once.
     *
     * @param set the ball set to time
     * @param player the account the timer belongs to
     * @param millis the duration in milliseconds
     */
    public void startFor(BallSet set, UUID player, long millis) {
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        String key = data.key(set, player, identity(), profiles);
        data.begin(key, wallClock.getAsLong(), millis);
        access.flush();
        DormantSync.syncAll();
    }

    /**
     * The duration a set currently runs for: the pinned override or the
     * configured default.
     *
     * @param set the ball set asked about
     * @return the duration in milliseconds
     */
    public long currentDuration(BallSet set) {
        CooldownData data = access.get();
        return data == null ? set.durationMillis()
                : data.duration(set, set.durationMillis());
    }

    /**
     * The pinned duration override for a set, for the duration get
     * feedback.
     *
     * @param set the ball set asked about
     * @return the pinned override in milliseconds, or null when the set
     *     runs on the configured default
     */
    public Long pinnedDuration(BallSet set) {
        CooldownData data = access.get();
        return data == null ? null : data.durationOverride(set);
    }

    /**
     * Pins a set's duration (the duration set command), writing the store
     * out at once.
     *
     * @param set the ball set to pin
     * @param millis the duration in milliseconds
     */
    public void pinDuration(BallSet set, long millis) {
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        data.setDuration(set, millis);
        access.flush();
        DormantSync.syncAll();
    }

    /**
     * Clears one account's timer for a set (the cooldown reset command):
     * the shared timer in shared scope, the account's keys otherwise.
     *
     * @param set the ball set to reset
     * @param player the account whose timer ends
     */
    public void resetFor(BallSet set, UUID player) {
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        if (data.scope() == Scope.SHARED) {
            data.clear(set.key);
        } else {
            data.clear(data.accountKey(set, player));
            data.clear(set.key + ":" + player);
        }
        access.flush();
        DormantSync.syncAll();
    }

    /**
     * Clears every set's timer for one account (the profile clear-all
     * command), writing the store out at once.
     *
     * @param player the account whose timers end
     */
    public void resetAccount(UUID player) {
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        for (BallSet set : BallSet.values()) {
            data.clear(data.accountKey(set, player));
            data.clear(set.key + ":" + player);
        }
        access.flush();
        DormantSync.syncAll();
    }

    /**
     * Clears every timer (the cooldown reset all command), writing the
     * store out at once.
     */
    public void resetAll() {
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        data.clearAll();
        access.flush();
        DormantSync.syncAll();
    }

    /** @return the persisted ownership scope, personal before a store exists */
    public Scope scope() {
        CooldownData data = access.get();
        return data == null ? Scope.PERSONAL : data.scope();
    }

    /** @return the persisted time mode, realtime before a store exists */
    public TimeMode timeMode() {
        CooldownData data = access.get();
        return data == null ? TimeMode.REALTIME : data.timeMode();
    }

    /**
     * Switches the ownership scope, preserving every remaining cooldown,
     * and writes the store out.
     *
     * @param scope the scope to run under
     */
    public void switchScope(Scope scope) {
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        data.setScope(scope, wallClock.getAsLong());
        access.flush();
        DormantSync.syncAll();
    }

    /**
     * Switches the clock, rewriting every deadline onto the new basis, and
     * writes the store out.
     *
     * @param mode the time mode to run under
     */
    public void switchTimeMode(TimeMode mode) {
        CooldownData data = access.get();
        if (data == null) {
            return;
        }
        data.setTimeMode(mode, wallClock.getAsLong());
        access.flush();
        DormantSync.syncAll();
    }
}
//?}
