//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * The playtime reference: wall-clock milliseconds banked only while the
 * server is ticking with someone online (charter issue #36 section 3).
 *
 * <p>The reference is re-read on every server tick whatever the store says,
 * so time spent offline, or with an empty server, is never accumulated;
 * only the span between two ticks ever reaches a store. Login and logout
 * therefore need no clock work of their own - an account simply stops
 * being a candidate for the next span.</p>
 */
public final class PlaytimeClocks {

    private static final long NANOS_PER_MILLI = 1_000_000L;

    private final Set<UUID> online = new HashSet<>();
    private final LongSupplier nanoClock;

    private long lastNanos;

    /**
     * @param nanoClock the monotonic source to measure spans against
     */
    public PlaytimeClocks(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
        this.lastNanos = nanoClock.getAsLong();
    }

    /**
     * Marks an account as present for the spans to come.
     *
     * @param player the account that joined
     */
    public void login(UUID player) {
        online.add(player);
    }

    /**
     * Marks an account absent. Call {@link #tick} first so the span up to
     * this moment is banked before the account stops counting.
     *
     * @param player the account that left
     */
    public void logout(UUID player) {
        online.remove(player);
    }

    /**
     * @param player the account to check
     * @return whether the account is currently marked present
     */
    public boolean isOnline(UUID player) {
        return online.contains(player);
    }

    /**
     * Advances the reference and banks the span it just closed.
     *
     * @param data the live store, or null while the feature is off - the
     *     reference still advances so a later enable starts from now
     */
    public void tick(CooldownData data) {
        long now = nanoClock.getAsLong();
        long elapsed = Math.max(0L, (now - lastNanos) / NANOS_PER_MILLI);
        lastNanos = now;
        if (elapsed == 0L || online.isEmpty() || data == null) {
            return;
        }
        data.advance(online, elapsed);
    }
}
//?}
