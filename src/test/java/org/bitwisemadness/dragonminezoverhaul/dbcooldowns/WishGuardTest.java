//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Pins the wish guard's decision matrix and the ticket's atomicity
 * (charter issue #36 step 2): every scope and clock mode the persisted
 * store can name, ready and blocked states, and identities from the
 * account path to an unready character profile.
 *
 * <p>The rule under test is that a decision never writes: the ticket is a
 * plan handed to the caller, and only {@link DbCooldowns#commitWish}
 * touches the store - so a rejected selection leaves it exactly as it
 * found it.</p>
 */
class WishGuardTest {

    private static final UUID PLAYER = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    private static final long HOUR = 3_600_000L;

    private static final class FakeAccess implements CooldownDataAccess {
        private final CooldownData data;
        private int flushes;

        FakeAccess(CooldownData data) {
            this.data = data;
        }

        @Override
        public CooldownData get() {
            return data;
        }

        @Override
        public void flush() {
            flushes++;
        }
    }

    private static DbCooldowns service(CooldownData data) {
        return new DbCooldowns(new FakeAccess(data), new PlaytimeClocks(() -> 0L),
                () -> 1_000L, ProfileSource.ACCOUNT);
    }

    @Test
    void aReadyWishHandsOutATicketForTheStoreKey() {
        CooldownData data = CooldownData.fresh();
        DbCooldowns service = service(data);

        WishDecision decision = service.checkWish(BallSet.NAMEK, PLAYER);

        assertTrue(decision.ready(), "a fresh account is ready to wish");
        assertNotNull(decision.ticket(), "a ready decision carries its ticket");
        assertEquals(data.accountKey(BallSet.NAMEK, PLAYER), decision.ticket().key(),
                "the ticket names the key its timer will begin under");
        assertFalse(data.isDirty(), "deciding never writes");
    }

    @Test
    void aLiveTimerBlocksTheWishWithTheTimeLeft() {
        CooldownData data = CooldownData.fresh();
        data.begin(data.accountKey(BallSet.EARTH, PLAYER), 1_000L, 60_000L);
        // The setup begin marked the store dirty; clear it so the decision
        // itself is what the write assertion observes.
        data.setDirty(false);
        DbCooldowns service = service(data);

        WishDecision decision = service.checkWish(BallSet.EARTH, PLAYER);

        assertTrue(decision.blocked(), "a running timer blocks the wish");
        assertEquals(60_000L, decision.remainingMillis(),
                "the time left is the deadline minus the clock");
        assertFalse(data.isDirty(), "a blocked decision writes nothing");
    }

    @Test
    void theTicketCommitsOnlyWhenToldAndOnlyOnce() {
        CooldownData data = CooldownData.fresh();
        DbCooldowns service = service(data);
        WishTicket ticket = service.checkWish(BallSet.NAMEK, PLAYER).ticket();

        service.commitWish(ticket);
        long first = data.remaining(data.accountKey(BallSet.NAMEK, PLAYER), 1_000L);

        service.commitWish(ticket);
        long second = data.remaining(data.accountKey(BallSet.NAMEK, PLAYER), 1_000L);

        assertEquals(48L * HOUR, first, "the commit starts the configured timer");
        assertEquals(first, second, "a duplicate commit never restarts a live timer");
    }

    @Test
    void aRejectedSelectionSpendsNothing() {
        FakeAccess access = new FakeAccess(CooldownData.fresh());
        DbCooldowns service = new DbCooldowns(access, new PlaytimeClocks(() -> 0L),
                () -> 1_000L, ProfileSource.ACCOUNT);

        // The decision is taken and the ticket dropped: no commit call at
        // all, which is what the guard does for a rejected selection.
        assertNotNull(service.checkWish(BallSet.SUPER, PLAYER).ticket());
        service.commitWish(null);

        assertEquals(0, access.flushes, "an untimed wish never touches the store");
        assertFalse(access.data.isDirty(), "and never starts a timer");
    }

    @Test
    void anUnresolvedStoreReadsAsUntimed() {
        FakeAccess access = new FakeAccess(null);
        DbCooldowns service = new DbCooldowns(access, new PlaytimeClocks(() -> 0L),
                () -> 1_000L, ProfileSource.ACCOUNT);

        WishDecision decision = service.checkWish(BallSet.EARTH, PLAYER);

        assertFalse(decision.blocked(), "an off feature never blocks");
        assertTrue(decision.ticket() == null, "and never hands out a spend");
        assertEquals(0, access.flushes, "committing an untimed wish writes nothing");
    }

    @Test
    void anUnknownBallSetIsUntimed() {
        DbCooldowns service = service(CooldownData.fresh());

        WishDecision decision = service.checkWish(null, PLAYER);

        assertFalse(decision.blocked(), "a set this mod does not time is not blocked");
        assertTrue(decision.ticket() == null, "and carries no spend");
    }

    @Test
    void theSharedScopeBlocksAndTicketsOneServerWideKey() {
        CooldownData data = new CooldownData(Scope.SHARED, TimeMode.REALTIME,
                new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
        data.begin(BallSet.NAMEK.key, 1_000L, 60_000L);
        DbCooldowns service = service(data);

        WishDecision blocked = service.checkWish(BallSet.NAMEK, PLAYER);
        WishDecision free = service.checkWish(BallSet.EARTH, PLAYER);

        assertTrue(blocked.blocked(), "the shared timer blocks every account");
        assertEquals(60_000L, blocked.remainingMillis(), "on the shared clock");
        assertTrue(free.ready(), "an untimed set stays free");
        assertEquals(BallSet.EARTH.key, free.ticket().key(),
                "the shared ticket names the set, not an account");
    }

    @Test
    void thePlaytimeClockBlocksOnBankedTimeNotWallTime() {
        CooldownData data = new CooldownData(Scope.PERSONAL, TimeMode.PLAYTIME,
                new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
        String key = data.accountKey(BallSet.NAMEK, PLAYER);
        data.begin(key, 0L, 60_000L);
        // The wall clock never moves in this test; only the banked span does.
        data.advance(Set.of(PLAYER), 50_000L);
        DbCooldowns service = service(data);

        WishDecision decision = service.checkWish(BallSet.NAMEK, PLAYER);

        assertTrue(decision.blocked(), "banked playtime below the deadline still blocks");
        assertEquals(10_000L, decision.remainingMillis(),
                "the time left counts banked playtime, not wall time");
    }

    @Test
    void anUnreadyCharacterWishPendsAndSpendsNothing() {
        FakeAccess access = new FakeAccess(CooldownData.fresh());
        // A provider-backed source models AUTO as "character wanted": no
        // suffix on the account path, null when no character is ready. The
        // absorbed mod's semantics: refused with the pending message.
        ProfileSource unreadyCharacter = (identity, player) ->
                identity == Identity.ACCOUNT ? "" : null;
        DbCooldowns service = new DbCooldowns(access, new PlaytimeClocks(() -> 0L),
                () -> 1_000L, unreadyCharacter);

        WishDecision decision = service.checkWish(BallSet.EARTH, PLAYER);

        assertTrue(decision.pending(), "an unready character pends the wish");
        assertTrue(decision.ticket() == null, "a pending wish hands out no spend");
        service.commitWish(decision.ticket());
        assertFalse(access.data.isDirty(), "a pending wish starts no timer");
        assertEquals(0, access.flushes, "and never writes");
    }

    @Test
    void aReadyCharacterKeyJoinsTheProfileSuffix() {
        CooldownData data = CooldownData.fresh();
        ProfileSource slot = (identity, player) ->
                identity == Identity.ACCOUNT ? "" : "@dmzcharacterslots@c1";
        DbCooldowns service = new DbCooldowns(new FakeAccess(data),
                new PlaytimeClocks(() -> 0L), () -> 1_000L, slot);

        WishDecision decision = service.checkWish(BallSet.EARTH, PLAYER);

        assertTrue(decision.ready(), "a resolvable profile is ready");
        assertEquals(data.accountKey(BallSet.EARTH, PLAYER) + "@dmzcharacterslots@c1",
                decision.ticket().key(),
                "the character ticket names its own slot");
    }

    @Test
    void aPinnedIdentityChecksTheTaggedCharactersTimer() {
        CooldownData data = CooldownData.fresh();
        DbCooldowns service = service(data);
        String characterSuffix = "@dmzcharacterslots@c1";
        String characterKey = data.accountKey(BallSet.NAMEK, PLAYER) + characterSuffix;
        data.begin(characterKey, 1_000L, 60_000L);
        data.setDirty(false);

        // The tag pins the suffix: the verdict reads that character's key
        // even though the configured source would answer something else.
        WishDecision pinned = service.checkWish(BallSet.NAMEK, PLAYER, characterSuffix);
        WishDecision unpinned = service.checkWish(BallSet.NAMEK, PLAYER);

        assertTrue(pinned.blocked(), "the tagged character's live timer blocks");
        assertEquals(60_000L, pinned.remainingMillis(), "on that character's clock");
        assertTrue(unpinned.ready(), "the configured source does not see the tagged key");
        assertFalse(data.isDirty(), "deciding writes nothing");
    }
}
//?}
