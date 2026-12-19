//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The wish-cooldown service: it owns the playtime reference, gates every
 * store access on the {@code dbCooldowns} switch and exposes the two entry
 * points the wish flow calls (charter issue #36 step 1).
 *
 * <p>Listeners are instance methods registered once from the mod
 * constructor. Nothing here touches DragonMineZ itself yet - the step that
 * hooks the wish is separate - so the timers this class can start are the
 * ones its callers ask for.</p>
 */
public final class DbCooldowns {

    /** How often a dirty store is flushed to disk, in server ticks. */
    private static final int FLUSH_INTERVAL_TICKS = 200;

    private final CooldownDataAccess access;
    private final PlaytimeClocks playtime;
    private final LongSupplier wallClock;
    private final ProfileSource profiles;

    private int ticks;

    /**
     * @param access the store seam; see {@link OverworldCooldownData}
     */
    public DbCooldowns(CooldownDataAccess access) {
        this(access, new PlaytimeClocks(System::nanoTime), System::currentTimeMillis,
                ProfileSource.ACCOUNT);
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

    /** Server tick: bank playtime, then flush a dirty store now and then. */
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
    }

    /** Joins: the account starts counting from the next span. */
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            playtime.login(player.getUUID());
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
}
//?}
