//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/**
 * Pins the timer maths (charter issue #36 step 1, acceptance: "remaining-
 * time maths for both clock modes, key scoping matrix, NBT round-trip").
 *
 * <p>The offline-gap pair is the behaviour the two clock modes exist to
 * separate: a real-time deadline keeps falling while nobody plays, a
 * playtime deadline stops the moment the account does.</p>
 */
class CooldownDataTest {

    private static final UUID PLAYER = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID OTHER = UUID.fromString("99999999-8888-7777-6666-555555555555");

    private static final long DURATION = 5_000L;

    @Test
    void realTimeDeadlineFallsWhateverHappensInTheStore() {
        CooldownData data = store(Scope.PERSONAL, TimeMode.REALTIME);
        String key = data.key(BallSet.EARTH, PLAYER, Identity.ACCOUNT, ProfileSource.ACCOUNT);

        data.begin(key, 1_000L, DURATION);

        assertEquals(4_000L, data.remaining(key, 2_000L));
        assertEquals(0L, data.remaining(key, 6_000L));
        // No tick, no login, no clock movement: the wall clock alone ran out.
        assertEquals(0L, data.remaining(key, 999_999L));
    }

    @Test
    void aRunningTimerIgnoresLaterStartRequests() {
        CooldownData data = store(Scope.PERSONAL, TimeMode.REALTIME);
        String key = data.key(BallSet.EARTH, PLAYER, Identity.ACCOUNT, ProfileSource.ACCOUNT);

        data.begin(key, 1_000L, DURATION);
        data.begin(key, 2_000L, DURATION * 100L);

        assertEquals(4_000L, data.remaining(key, 2_000L));
    }

    @Test
    void playtimeBankingStopsWhileTheAccountIsAway() {
        CooldownData data = store(Scope.PERSONAL, TimeMode.PLAYTIME);
        String key = data.key(BallSet.EARTH, PLAYER, Identity.ACCOUNT, ProfileSource.ACCOUNT);
        data.begin(key, 0L, DURATION);

        data.advance(Set.of(PLAYER), 1_000L);
        assertEquals(4_000L, data.remaining(key, 0L));

        // The offline gap: the wall clock moves, the bank does not.
        data.advance(Set.of(), 60_000L);
        assertEquals(4_000L, data.remaining(key, 0L));

        data.advance(Set.of(OTHER), 60_000L);
        assertEquals(4_000L, data.remaining(key, 0L));

        data.advance(Set.of(PLAYER), 1_000L);
        assertEquals(3_000L, data.remaining(key, 0L));
    }

    @Test
    void sharedScopeTimesOneKeyForEveryone() {
        CooldownData data = store(Scope.SHARED, TimeMode.REALTIME);
        String key = data.key(BallSet.EARTH, PLAYER, Identity.ACCOUNT, ProfileSource.ACCOUNT);

        assertEquals("earth", key);
        assertEquals(key, data.key(BallSet.EARTH, OTHER, Identity.ACCOUNT,
                ProfileSource.ACCOUNT));

        data.begin(key, 1_000L, DURATION);
        assertEquals(4_000L,
                data.remainingActive(BallSet.EARTH, OTHER, Identity.ACCOUNT,
                        ProfileSource.ACCOUNT, 2_000L));
    }

    @Test
    void personalScopeKeepsAccountsApart() {
        CooldownData data = store(Scope.PERSONAL, TimeMode.REALTIME);
        String mine = data.key(BallSet.EARTH, PLAYER, Identity.ACCOUNT, ProfileSource.ACCOUNT);
        String theirs = data.key(BallSet.EARTH, OTHER, Identity.ACCOUNT, ProfileSource.ACCOUNT);

        assertEquals(data.accountKey(BallSet.EARTH, PLAYER), mine);
        assertTrue(mine.startsWith("earth_"), "personal keys carry the set id");
        assertTrue(!mine.equals(theirs), "accounts must not share a key");

        data.begin(mine, 1_000L, DURATION);
        assertEquals(4_000L, data.remaining(mine, 2_000L));
        assertEquals(0L, data.remaining(theirs, 2_000L));
    }

    @Test
    void identityOnlyChangesTheKeyWhenAProviderIsWired() {
        CooldownData data = store(Scope.PERSONAL, TimeMode.REALTIME);
        ProfileSource slotted = (identity, player) -> "_slot1";

        assertEquals(data.accountKey(BallSet.EARTH, PLAYER),
                data.key(BallSet.EARTH, PLAYER, Identity.AUTO, ProfileSource.ACCOUNT));
        assertEquals(data.accountKey(BallSet.EARTH, PLAYER),
                data.key(BallSet.EARTH, PLAYER, Identity.CHARACTER, ProfileSource.ACCOUNT));
        assertEquals(data.accountKey(BallSet.EARTH, PLAYER) + "_slot1",
                data.key(BallSet.EARTH, PLAYER, Identity.CHARACTER, slotted));
        assertEquals(data.accountKey(BallSet.EARTH, PLAYER) + "_slot1",
                data.key(BallSet.EARTH, PLAYER, Identity.AUTO, slotted));
    }

    @Test
    void aProfileThatIsNotReadyFailsLoudlyInsteadOfSilentlyMerging() {
        CooldownData data = store(Scope.PERSONAL, TimeMode.REALTIME);
        ProfileSource pending = (identity, player) -> null;

        assertThrows(IllegalStateException.class,
                () -> data.key(BallSet.EARTH, PLAYER, Identity.CHARACTER, pending));
    }

    @Test
    void anInheritedSharedTimerBlocksUntilItIsUsedUp() {
        Map<String, Long> inherited = new HashMap<>();
        inherited.put(BallSet.EARTH.key, 10_000L);
        CooldownData data = new CooldownData(Scope.PERSONAL, TimeMode.REALTIME,
                new HashMap<>(), new HashMap<>(), new HashMap<>(), inherited);

        assertEquals(4_000L, data.remainingActive(BallSet.EARTH, PLAYER, Identity.ACCOUNT,
                ProfileSource.ACCOUNT, 6_000L));
        // Once seeded it is the account's own timer: it keeps falling after
        // the seed would have gone stale on a shared clock.
        assertEquals(3_000L, data.remainingActive(BallSet.EARTH, PLAYER, Identity.ACCOUNT,
                ProfileSource.ACCOUNT, 7_000L));
        assertEquals(0L, data.remainingActive(BallSet.EARTH, PLAYER, Identity.ACCOUNT,
                ProfileSource.ACCOUNT, 11_000L));
    }

    @Test
    void playtimeInheritanceIsARawCountNotAMoment() {
        Map<String, Long> realtimeSeed = new HashMap<>();
        realtimeSeed.put(BallSet.EARTH.key, 4_000L);
        CooldownData realtime = new CooldownData(Scope.PERSONAL, TimeMode.REALTIME,
                new HashMap<>(), new HashMap<>(), new HashMap<>(), realtimeSeed);
        // Real time: the seed is an absolute moment, already stale by 6000.
        assertEquals(0L, realtime.remainingActive(BallSet.EARTH, PLAYER, Identity.ACCOUNT,
                ProfileSource.ACCOUNT, 6_000L));

        Map<String, Long> playtimeSeed = new HashMap<>();
        playtimeSeed.put(BallSet.EARTH.key, 4_000L);
        CooldownData playtime = new CooldownData(Scope.PERSONAL, TimeMode.PLAYTIME,
                new HashMap<>(), new HashMap<>(), new HashMap<>(), playtimeSeed);
        playtime.begin(playtime.accountKey(BallSet.EARTH, OTHER), 0L, 1L);
        playtime.advance(Set.of(PLAYER), 1_000L);

        // Playtime: the seed is a count to burn through, anchored on the
        // account's clock when it is inherited - so it starts whole, and
        // only the banking after that moment eats into it.
        assertEquals(4_000L, playtime.remainingActive(BallSet.EARTH, PLAYER,
                Identity.ACCOUNT, ProfileSource.ACCOUNT, 0L));
        playtime.advance(Set.of(PLAYER), 1_000L);
        assertEquals(3_000L, playtime.remainingActive(BallSet.EARTH, PLAYER,
                Identity.ACCOUNT, ProfileSource.ACCOUNT, 0L));
    }

    @Test
    void survivesAnNBTRoundTrip() {
        CooldownData data = store(Scope.PERSONAL, TimeMode.PLAYTIME);
        String key = data.key(BallSet.SUPER, PLAYER, Identity.ACCOUNT, ProfileSource.ACCOUNT);
        data.begin(key, 0L, DURATION);
        data.setDuration(BallSet.SUPER, 90_000L);
        data.advance(Set.of(PLAYER), 1_000L);

        CooldownData reloaded = CooldownData.load(data.save(new CompoundTag()));

        assertEquals(Scope.PERSONAL, reloaded.scope());
        assertEquals(TimeMode.PLAYTIME, reloaded.timeMode());
        assertEquals(4_000L, reloaded.remaining(key, 0L));
        assertEquals(90_000L, reloaded.duration(BallSet.SUPER, 1L));
    }

    @Test
    void durationOverridesRespectTheAcceptedRange() {
        CooldownData data = store(Scope.PERSONAL, TimeMode.REALTIME);

        data.setDuration(BallSet.EARTH, 0L);
        assertEquals(0L, data.duration(BallSet.EARTH, 123L));
        assertThrows(IllegalArgumentException.class, () -> data.setDuration(BallSet.EARTH, -1L));
        assertThrows(IllegalArgumentException.class,
                () -> data.setDuration(BallSet.EARTH, DurationParser.MAX_MILLIS + 1L));

        Map<String, Long> overrides = new HashMap<>();
        overrides.put(BallSet.EARTH.key, -5L);
        overrides.put(BallSet.NAMEK.key, DurationParser.MAX_MILLIS + 1L);
        CooldownData tampered = new CooldownData(Scope.PERSONAL, TimeMode.REALTIME,
                new HashMap<>(), overrides, new HashMap<>(), new HashMap<>());
        assertEquals(123L, tampered.duration(BallSet.EARTH, 123L));
        assertEquals(456L, tampered.duration(BallSet.NAMEK, 456L));
    }

    private static CooldownData store(Scope scope, TimeMode timeMode) {
        return new CooldownData(scope, timeMode,
                new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
    }
}
//?}
