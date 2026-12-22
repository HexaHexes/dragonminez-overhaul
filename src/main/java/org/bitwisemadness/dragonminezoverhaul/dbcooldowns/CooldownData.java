//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The persisted wish-cooldown state: deadlines, duration overrides, the
 * playtime clocks and the scope and time mode the timers run under.
 *
 * <p>Own storage name and schema (charter issue #36 section 2), so rolling
 * back to the source mod re-reads its own untouched file. The payload keys
 * match what that mod wrote, which is what lets {@link SourceMigration}
 * carry live timers across the jar swap.</p>
 *
 * <p>A deadline is stored as "the moment it lapses" on whichever clock the
 * mode selects: wall-clock milliseconds for {@link TimeMode#REALTIME}, and
 * the accumulated online milliseconds of {@link TimeMode#PLAYTIME}
 * otherwise. Everything else is derived from that one rule.</p>
 */
public final class CooldownData extends SavedData {

    /** Our storage file, {@code data/<name>.dat} in the overworld. */
    public static final String STORAGE_NAME = "dragonminez_overhaul_cooldowns";

    /** Schema of the payload {@link #save} writes. */
    public static final int SCHEMA = 1;

    /** The clock a timer with no player part draws from. */
    public static final String SHARED_CLOCK = "shared";

    private final Map<String, Long> deadlines;
    private final Map<String, Long> durationOverrides;
    private final Map<String, Long> clocks;
    private final Map<String, Long> inherited;

    private Scope scope;
    private TimeMode timeMode;

    /**
     * @param scope whether timers are shared or per account
     * @param timeMode which clock deadlines count against
     * @param deadlines key to lapse moment
     * @param durationOverrides set key to a pinned duration in milliseconds
     * @param clocks playtime clock key to banked milliseconds
     * @param inherited set key to a timer carried over from shared scope
     */
    public CooldownData(Scope scope, TimeMode timeMode,
                        Map<String, Long> deadlines, Map<String, Long> durationOverrides,
                        Map<String, Long> clocks, Map<String, Long> inherited) {
        this.scope = scope;
        this.timeMode = timeMode;
        this.deadlines = deadlines;
        this.durationOverrides = durationOverrides;
        this.clocks = clocks;
        this.inherited = inherited;
    }

    /** @return an empty store on the source mod's shipped defaults */
    public static CooldownData fresh() {
        return new CooldownData(Scope.PERSONAL, TimeMode.REALTIME,
                new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
    }

    /**
     * Reads our payload back from disk.
     *
     * @param tag the payload written by {@link #save}
     * @return the store it describes
     */
    public static CooldownData load(CompoundTag tag) {
        return new CooldownData(
                scopeOf(tag.getString("scope")),
                timeModeOf(tag.getString("timeMode")),
                longs(tag.getCompound("deadlines")),
                longs(tag.getCompound("durationOverrides")),
                longs(tag.getCompound("onlineClocks")),
                longs(tag.getCompound("inherited")));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("schema", SCHEMA);
        tag.putString("scope", scope.name());
        tag.putString("timeMode", timeMode.name());
        putLongs(tag, "deadlines", deadlines);
        putLongs(tag, "durationOverrides", durationOverrides);
        putLongs(tag, "onlineClocks", clocks);
        putLongs(tag, "inherited", inherited);
        return tag;
    }

    /** @return whether timers are shared across the whole server */
    public Scope scope() {
        return scope;
    }

    /** @return which clock deadlines count against */
    public TimeMode timeMode() {
        return timeMode;
    }

    /**
     * The key a timer is stored under.
     *
     * @param set the ball set being timed
     * @param player the account wishing
     * @param identity the configured personal-cooldown identity
     * @param profiles the profile seam; see {@link ProfileSource}
     * @return the bare set key in shared scope, otherwise the account key
     *     with any profile suffix
     * @throws IllegalStateException when a profile is wanted but not ready
     */
    public String key(BallSet set, UUID player, Identity identity, ProfileSource profiles) {
        if (scope == Scope.SHARED) {
            return set.key;
        }
        String suffix = profiles.suffix(identity, player);
        if (suffix == null) {
            throw new IllegalStateException("Character profile not ready");
        }
        return accountKey(set, player) + suffix;
    }

    /**
     * The account half of a personal key: {@code <set>_<uuid>}.
     *
     * @param set the ball set being timed
     * @param player the account wishing
     * @return the account key
     */
    public String accountKey(BallSet set, UUID player) {
        return set.key + "_" + player;
    }

    /**
     * Time left on one stored key.
     *
     * @param key the key as {@link #key} would build it
     * @param now the current wall clock, or the playtime reading
     * @return milliseconds remaining, never negative
     */
    public long remaining(String key, long now) {
        Long deadline = deadlines.get(key);
        if (deadline == null) {
            return 0L;
        }
        return Math.max(0L, deadline - clock(key, now));
    }

    /**
     * Time left for a player, folding in any timer inherited from a shared
     * store. The account key and the personal key both count, so a player
     * who is still waiting out an older shared timer stays blocked.
     *
     * @param set the ball set being timed
     * @param player the account wishing
     * @param identity the configured personal-cooldown identity
     * @param profiles the profile seam; see {@link ProfileSource}
     * @param now the current wall clock
     * @return milliseconds remaining, never negative
     */
    public long remainingActive(BallSet set, UUID player, Identity identity,
                                ProfileSource profiles, long now) {
        if (scope == Scope.SHARED) {
            return remaining(set.key, now);
        }
        String account = accountKey(set, player);
        inherit(set, account, now);
        return Math.max(remaining(account, now),
                remaining(key(set, player, identity, profiles), now));
    }

    /**
     * Copies a timer inherited from shared scope onto one account's clock,
     * the first time that account asks. The seed is an absolute moment in
     * real time and a raw millisecond count in playtime, because a playtime
     * clock cannot express a moment the account was not there for.
     *
     * @param set the ball set being inherited
     * @param accountKey the account key to seed
     * @param now the current wall clock
     */
    public void inherit(BallSet set, String accountKey, long now) {
        if (scope != Scope.PERSONAL || deadlines.containsKey(accountKey)) {
            return;
        }
        Long seed = inherited.get(set.key);
        if (seed == null) {
            return;
        }
        long left = timeMode == TimeMode.REALTIME ? Math.max(0L, seed - now) : seed;
        deadlines.put(accountKey, Math.addExact(clock(accountKey, now), left));
        setDirty();
    }

    /**
     * Starts a timer, unless one is already running.
     *
     * @param key the key to time
     * @param now the current wall clock
     * @param millis how long the timer lasts
     */
    public void begin(String key, long now, long millis) {
        if (remaining(key, now) > 0L) {
            return;
        }
        deadlines.put(key, Math.addExact(clock(key, now), millis));
        setDirty();
    }

    /**
     * The duration a set actually runs for: its pinned override when that
     * override is inside the accepted range, otherwise the caller's value
     * (the configured default).
     *
     * @param set the ball set being timed
     * @param fallbackMillis the configured default in milliseconds
     * @return the duration to use
     */
    public long duration(BallSet set, long fallbackMillis) {
        Long override = durationOverrides.get(set.key);
        if (override != null && override >= 0L && override <= DurationParser.MAX_MILLIS) {
            return override;
        }
        return fallbackMillis;
    }

    /**
     * Pins a set's duration, ignoring the configured knob from then on.
     *
     * @param set the ball set to pin
     * @param millis the duration in milliseconds
     * @throws IllegalArgumentException outside 0..3650 days
     */
    public void setDuration(BallSet set, long millis) {
        DurationParser.validate(millis);
        durationOverrides.put(set.key, millis);
        setDirty();
    }

    /**
     * Banks elapsed playtime into the clocks of the players who were online
     * for it. The shared clock moves whenever anyone is present; a personal
     * clock moves only for its own owner, so an absent player's timer never
     * runs down.
     *
     * @param online the accounts online for this interval
     * @param millis how long the interval lasted
     */
    public void advance(Set<UUID> online, long millis) {
        if (timeMode != TimeMode.PLAYTIME || millis <= 0L || online.isEmpty()) {
            return;
        }
        bump(SHARED_CLOCK, millis);
        for (String key : deadlines.keySet()) {
            String clockKey = clockKeyOf(key);
            if (SHARED_CLOCK.equals(clockKey)) {
                continue;
            }
            UUID owner = ownerOf(clockKey);
            if (owner != null && online.contains(owner)) {
                bump(clockKey, millis);
            }
        }
        setDirty();
    }

    /**
     * Clears one timer (the reset command's per-player work).
     *
     * @param key the key as {@link #key} or {@link #accountKey} built it
     */
    public void clear(String key) {
        if (deadlines.remove(key) != null) {
            setDirty();
        }
    }

    /** Clears every timer (the reset-all command's work). */
    public void clearAll() {
        if (!deadlines.isEmpty()) {
            deadlines.clear();
            setDirty();
        }
    }

    /** Clears every timer of one ball set, shared and personal alike. */
    public void clearSet(BallSet set) {
        boolean changed = deadlines.remove(set.key) != null;
        changed |= deadlines.keySet().removeIf(
                key -> key.startsWith(set.key + "_") || key.startsWith(set.key + ":"));
        if (changed) {
            setDirty();
        }
    }

    /** @return the pinned duration override for a set, or null when unset */
    public Long durationOverride(BallSet set) {
        return durationOverrides.get(set.key);
    }

    /**
     * Switches the ownership scope with every remaining cooldown preserved:
     * moving to personal seeds each account from the shared timer through
     * the inherited mechanism on its first ask, and moving to shared gives
     * the shared timer the longest wait any account still carries.
     *
     * @param newScope the scope to run under from now on
     * @param now the current wall clock
     */
    public void setScope(Scope newScope, long now) {
        if (newScope == scope) {
            return;
        }
        if (newScope == Scope.PERSONAL) {
            for (BallSet set : BallSet.values()) {
                long left = remaining(set.key, now);
                if (left > 0L) {
                    inherited.put(set.key, timeMode == TimeMode.REALTIME
                            ? Math.addExact(clock(SHARED_CLOCK, now), left) : left);
                }
            }
        } else {
            for (BallSet set : BallSet.values()) {
                long latest = latestRemaining(set, now);
                if (latest > 0L) {
                    deadlines.put(set.key,
                            Math.addExact(clock(SHARED_CLOCK, now), latest));
                }
            }
        }
        scope = newScope;
        setDirty();
    }

    /**
     * Switches the clock with every remaining cooldown preserved: each
     * deadline is rewritten onto the new clock's basis at the same time
     * left, so no timer jumps or vanishes.
     *
     * @param newMode the time mode to run under from now on
     * @param now the current wall clock
     */
    public void setTimeMode(TimeMode newMode, long now) {
        if (newMode == timeMode) {
            return;
        }
        Map<String, Long> rewritten = new HashMap<>();
        for (Map.Entry<String, Long> entry : deadlines.entrySet()) {
            long left = remaining(entry.getKey(), now);
            long base = newMode == TimeMode.REALTIME ? now
                    : clock(entry.getKey(), now);
            rewritten.put(entry.getKey(), Math.addExact(base, left));
        }
        deadlines.clear();
        deadlines.putAll(rewritten);
        timeMode = newMode;
        setDirty();
    }

    /** The longest wait any timer of a set still carries. */
    private long latestRemaining(BallSet set, long now) {
        long latest = remaining(set.key, now);
        for (String key : deadlines.keySet()) {
            if (key.startsWith(set.key + "_") || key.startsWith(set.key + ":")) {
                latest = Math.max(latest, remaining(key, now));
            }
        }
        return latest;
    }

    private long clock(String key, long now) {
        if (timeMode == TimeMode.REALTIME) {
            return now;
        }
        return clocks.getOrDefault(clockKeyOf(key), 0L);
    }

    private void bump(String clockKey, long millis) {
        Long banked = clocks.get(clockKey);
        clocks.put(clockKey, banked == null ? millis : Math.addExact(banked, millis));
    }

    private static String clockKeyOf(String key) {
        int split = key.indexOf('_');
        return split < 0 ? SHARED_CLOCK : key.substring(split + 1);
    }

    private static UUID ownerOf(String clockKey) {
        int split = clockKey.indexOf('_');
        String candidate = split < 0 ? clockKey : clockKey.substring(0, split);
        try {
            return UUID.fromString(candidate);
        } catch (IllegalArgumentException notAUuid) {
            return null;
        }
    }

    private static Scope scopeOf(String name) {
        for (Scope value : Scope.values()) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return Scope.PERSONAL;
    }

    private static TimeMode timeModeOf(String name) {
        for (TimeMode value : TimeMode.values()) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return TimeMode.REALTIME;
    }

    private static Map<String, Long> longs(CompoundTag source) {
        Map<String, Long> values = new HashMap<>();
        for (String key : source.getAllKeys()) {
            values.put(key, source.getLong(key));
        }
        return values;
    }

    private static void putLongs(CompoundTag tag, String name, Map<String, Long> values) {
        CompoundTag copy = new CompoundTag();
        for (Map.Entry<String, Long> entry : values.entrySet()) {
            copy.putLong(entry.getKey(), entry.getValue());
        }
        tag.put(name, copy);
    }
}
//?}
