//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Pins the one-shot read of the source mod's cooldown file (charter issue
 * #36 section 2: "migrates live deadlines... without altering the source
 * file").
 *
 * <p>The fixtures are laid out from that mod's own save order: schema 3
 * carries the scope and time mode, anything below schema 2 only has the
 * bare set timers, and the super set gets its 72h default pinned exactly
 * as its loader did.</p>
 */
class SourceMigrationTest {

    @Test
    void aSchemaThreePayloadCarriesEveryTimerIntoOurLayout() {
        CompoundTag payload = sourcePayload(3);
        payload.putString("scope", "SHARED");
        payload.putString("timeMode", "PLAYTIME");
        CompoundTag deadlines = new CompoundTag();
        deadlines.putLong(BallSet.EARTH.key, 5_000L);
        payload.put("deadlines", deadlines);
        CompoundTag clocks = new CompoundTag();
        clocks.putLong(CooldownData.SHARED_CLOCK, 1_000L);
        payload.put("onlineClocks", clocks);
        CompoundTag inherited = new CompoundTag();
        inherited.putLong(BallSet.NAMEK.key, 700L);
        payload.put("inherited", inherited);

        SourceMigration.State state = SourceMigration.fromTag(payload);

        assertEquals(Scope.SHARED, state.scope());
        assertEquals(TimeMode.PLAYTIME, state.timeMode());
        assertEquals(5_000L, state.deadlines().get(BallSet.EARTH.key));
        assertEquals(1_000L, state.clocks().get(CooldownData.SHARED_CLOCK));
        assertEquals(700L, state.inherited().get(BallSet.NAMEK.key));

        CooldownData data = state.toCooldownData();
        assertEquals(4_000L, data.remaining(BallSet.EARTH.key, 0L),
                "the shared clock must be the one the deadline counts against");
    }

    @Test
    void aSchemaTwoPayloadReadsTheScopeAndTimeMode() {
        CompoundTag payload = sourcePayload(2);
        payload.putString("scope", "SHARED");
        payload.putString("timeMode", "PLAYTIME");

        SourceMigration.State state = SourceMigration.fromTag(payload);

        assertEquals(Scope.SHARED, state.scope());
        assertEquals(TimeMode.PLAYTIME, state.timeMode());
    }

    @Test
    void preSchemaTwoTimersBecomeInheritedSeeds() {
        CompoundTag payload = sourcePayload(1);
        CompoundTag deadlines = new CompoundTag();
        deadlines.putLong(BallSet.EARTH.key, 4_000L);
        deadlines.putLong(BallSet.NAMEK.key, 9_000L);
        payload.put("deadlines", deadlines);

        SourceMigration.State state = SourceMigration.fromTag(payload);

        assertEquals(Scope.PERSONAL, state.scope());
        assertEquals(TimeMode.REALTIME, state.timeMode());
        assertNull(state.deadlines().get(BallSet.EARTH.key),
                "the bare set timer must not stay a shared key");
        assertEquals(4_000L, state.inherited().get(BallSet.EARTH.key));
        assertEquals(9_000L, state.inherited().get(BallSet.NAMEK.key));
        assertEquals(259_200_000L, state.durationOverrides().get(BallSet.SUPER.key),
                "the shipped 72h super default must be pinned");
    }

    @Test
    void anAdminPinnedSuperDurationSurvivesTheUpgrade() {
        CompoundTag payload = sourcePayload(1);
        CompoundTag overrides = new CompoundTag();
        overrides.putLong(BallSet.SUPER.key, 60_000L);
        payload.put("durationOverrides", overrides);

        SourceMigration.State state = SourceMigration.fromTag(payload);

        assertEquals(60_000L, state.durationOverrides().get(BallSet.SUPER.key),
                "an explicit duration must never be overwritten by the default");
    }

    @Test
    void theSourceFileIsReadButNeverWritten(@TempDir Path dir) throws IOException {
        Path file = dir.resolve(SourceMigration.SOURCE_STORAGE_NAME + ".dat");
        CompoundTag payload = sourcePayload(3);
        CompoundTag deadlines = new CompoundTag();
        deadlines.putLong(BallSet.SUPER.key, 12_345L);
        payload.put("deadlines", deadlines);
        CompoundTag outer = new CompoundTag();
        outer.put("data", payload);
        NbtIo.writeCompressed(outer, file.toFile());
        byte[] before = Files.readAllBytes(file);

        SourceMigration.State state = SourceMigration.read(dir);

        assertNotNull(state, "the source file must be picked up");
        assertEquals(12_345L, state.deadlines().get(BallSet.SUPER.key));
        assertArrayEquals(before, Files.readAllBytes(file),
                "migration must leave the source file untouched");
    }

    @Test
    void noSourceFileMeansNoMigration(@TempDir Path dir) {
        assertNull(SourceMigration.read(dir));
    }

    @Test
    void anUnreadableSourceFileFallsBackToAnEmptyStart(@TempDir Path dir)
            throws IOException {
        Files.write(dir.resolve(SourceMigration.SOURCE_STORAGE_NAME + ".dat"),
                new byte[] {0x01, 0x02, 0x03});

        assertNull(SourceMigration.read(dir),
                "a corrupt source file must not stop the world booting");
    }

    /** A bare payload at the given schema, in the source mod's save order. */
    private static CompoundTag sourcePayload(int schema) {
        CompoundTag payload = new CompoundTag();
        payload.putInt("schema", schema);
        payload.put("deadlines", new CompoundTag());
        payload.put("durationOverrides", new CompoundTag());
        payload.put("onlineClocks", new CompoundTag());
        payload.put("inherited", new CompoundTag());
        return payload;
    }
}
//?}
