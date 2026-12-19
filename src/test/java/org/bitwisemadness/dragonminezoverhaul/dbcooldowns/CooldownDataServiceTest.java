//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Pins the service layer (charter issue #36 step 1, acceptance: "enabled=false
 * must perform zero writes / create no files").
 *
 * <p>The seam under test is the whole point of it: a store that cannot be
 * resolved is a store that cannot be written, so the disabled path is
 * covered without a Minecraft server anywhere in sight. The playtime spans
 * are driven through an injected monotonic source, which is what lets the
 * banking rule be pinned tick by tick.</p>
 */
class CooldownDataServiceTest {

    private static final UUID PLAYER = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    private static final long HOUR = 3_600_000L;

    /** A monotonic source the test winds forward by hand. */
    private static final class NanoSource {
        private long nanos;

        long get() {
            return nanos;
        }

        void advanceSeconds(long seconds) {
            nanos += seconds * 1_000_000_000L;
        }
    }

    private static final class FakeAccess implements CooldownDataAccess {
        private final CooldownData data;
        private int gets;
        private int flushes;

        FakeAccess(CooldownData data) {
            this.data = data;
        }

        @Override
        public CooldownData get() {
            gets++;
            return data;
        }

        @Override
        public void flush() {
            flushes++;
        }
    }

    /** A server END tick; the handler only ever reads the phase. */
    private static net.minecraftforge.event.TickEvent.ServerTickEvent endTick() {
        return new net.minecraftforge.event.TickEvent.ServerTickEvent(
                net.minecraftforge.event.TickEvent.Phase.END, () -> true, null);
    }

    @Test
    void aResolvedStoreStartsAndReadsBackTheConfiguredDuration() {
        CooldownData data = CooldownData.fresh();
        FakeAccess access = new FakeAccess(data);
        DbCooldowns service = new DbCooldowns(access, new PlaytimeClocks(() -> 0L),
                () -> 1_000L, ProfileSource.ACCOUNT);

        service.startCooldown(BallSet.EARTH, PLAYER);

        long left = service.remaining(BallSet.EARTH, PLAYER);
        assertEquals(24L * HOUR, left, "the shipped default is 24h");
        assertEquals(2, access.gets, "one read to start the timer, one to ask it");
        assertEquals(0, access.flushes, "the service never flushes on its own");
    }

    @Test
    void anUnresolvedStoreIsNeverWrittenTo() {
        FakeAccess access = new FakeAccess(null);
        DbCooldowns service = new DbCooldowns(access, new PlaytimeClocks(() -> 0L),
                () -> 1_000L, ProfileSource.ACCOUNT);

        service.startCooldown(BallSet.EARTH, PLAYER);
        service.remaining(BallSet.EARTH, PLAYER);
        service.onServerStopping(null);

        assertEquals(3, access.gets, "every call goes through the gate");
        assertEquals(0, access.flushes,
                "a disabled feature must perform zero writes");
    }

    @Test
    void aDirtyStoreIsFlushedOnlyOnTheInterval() {
        NanoSource nanos = new NanoSource();
        CooldownData data = new CooldownData(Scope.PERSONAL, TimeMode.PLAYTIME,
                new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
        FakeAccess access = new FakeAccess(data);
        PlaytimeClocks playtime = new PlaytimeClocks(nanos::get);
        DbCooldowns service = new DbCooldowns(access, playtime, () -> 1_000L,
                ProfileSource.ACCOUNT);
        playtime.login(PLAYER);
        String key = data.accountKey(BallSet.EARTH, PLAYER);
        data.begin(key, 0L, 60_000L);

        // Forty seconds of server ticks with the owner online: the timer
        // must run down tick by tick, and a clean store must stay unwritten.
        for (int i = 0; i < 40; i++) {
            nanos.advanceSeconds(1);
            service.onServerTick(endTick());
        }
        assertEquals(20_000L, data.remaining(key, 0L),
                "playtime ticks bank one second per tick");
        assertEquals(0, access.flushes, "the first flush waits for the interval");

        // Cross the 200-tick interval: the dirty store goes to disk once.
        for (int i = 0; i < 160; i++) {
            nanos.advanceSeconds(1);
            service.onServerTick(endTick());
        }
        assertEquals(1, access.flushes, "a dirty store flushes at the interval");
        assertEquals(0, data.remaining(key, 0L), "the timer lapsed while ticking");
    }

    @Test
    void stoppingFlushesWhateverTheIntervalWouldHaveWaitedFor() {
        NanoSource nanos = new NanoSource();
        CooldownData data = CooldownData.fresh();
        FakeAccess access = new FakeAccess(data);
        PlaytimeClocks playtime = new PlaytimeClocks(nanos::get);
        DbCooldowns service = new DbCooldowns(access, playtime, () -> 1_000L,
                ProfileSource.ACCOUNT);
        service.startCooldown(BallSet.SUPER, PLAYER);
        nanos.advanceSeconds(5);

        service.onServerStopping(null);

        assertEquals(1, access.flushes, "shutdown writes without waiting a tick");
    }

    @Test
    void aStoreThatIsNeverResolvedStaysInert() {
        FakeAccess access = new FakeAccess(null);
        DbCooldowns service = new DbCooldowns(access, new PlaytimeClocks(() -> 0L),
                () -> 1_000L, ProfileSource.ACCOUNT);

        service.startCooldown(BallSet.SUPER, PLAYER);

        assertEquals(0L, service.remaining(BallSet.SUPER, PLAYER),
                "an off feature never reports a cooldown");
        assertTrue(access.flushes == 0, "and never writes");
    }
}
//?}
