//? if forge {
package org.bitwisemadness.dragonminezoverhaul.gametest;

import com.dragonminez.common.quest.QuestLocationHelper;
import com.dragonminez.common.quest.QuestObjective;
import com.dragonminez.common.quest.objectives.CoordsObjective;
import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.fml.ModList;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.network.MarkerPacketS2C;
import org.bitwisemadness.dragonminezoverhaul.network.RouteHopS2C;
import org.bitwisemadness.dragonminezoverhaul.quest.DmzObjectiveTargets;
import org.bitwisemadness.dragonminezoverhaul.quest.MarkerTarget;
import org.bitwisemadness.dragonminezoverhaul.quest.ObjectiveDispatch;
import org.bitwisemadness.dragonminezoverhaul.quest.ObjectivePlan;
import org.bitwisemadness.dragonminezoverhaul.quest.ObjectiveTargets;
import org.bitwisemadness.dragonminezoverhaul.quest.QuestMarkerService;
import org.bitwisemadness.dragonminezoverhaul.quest.RoutePlanner;
import org.bitwisemadness.dragonminezoverhaul.quest.SearchBudget;
import org.bitwisemadness.dragonminezoverhaul.quest.StoryBridge;

/**
 * Quest marker gametests (issues #29 and #30): DragonMine Z's own
 * placement rows resolve to their anchor through the production resolver,
 * the production marker service syncs an anchor once, stays quiet while
 * nothing changes, re-searches after a teleport, follows an objective
 * change and clears on arrival, and the route planner reads the live pod
 * destination registry - all through recording sinks, never the network,
 * because a directly constructed player is not in the player list.
 *
 * <p>Keep the {@code expectedTests} count in {@code build.forge.gradle} in
 * sync with the number of {@code @GameTest} methods here, or the harness
 * fails the run.</p>
 */
@GameTestHolder(DragonMineZOverhaul.MOD_ID)
@PrefixGameTestTemplate(false)
public final class QuestMarkerGameTests {

    private QuestMarkerGameTests() {
    }

    /**
     * A seeded placements row resolves to exactly its dimension and
     * position: the resolver reads DragonMine Z's real file schema, so a
     * marker lands where the pack placed the npc.
     */
    @GameTest(template = "empty")
    public static void npc_placement_rows_resolve_to_their_anchor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "overhaul-marker-npc"));
        Path file = level.getServer().getWorldPath(LevelResource.ROOT)
                .resolve("dragonminez").resolve("npcs").resolve("placements.json");
        byte[] original = null;
        try {
            original = Files.exists(file) ? Files.readAllBytes(file) : null;
            Path directory = file.getParent();
            if (directory != null) {
                Files.createDirectories(directory);
            }
            String dimension = level.dimension().location().toString();
            Files.writeString(file, "[{\"id\":\"overhaul_test\",\"entity\":\"minecraft:villager\","
                    + "\"npc_id\":\"overhaul_test_npc\",\"dimension\":\"" + dimension + "\","
                    + "\"x\":100.0,\"y\":64.0,\"z\":-200.0}]");
            Optional<MarkerTarget> target = new DmzObjectiveTargets().npc(player,
                    "overhaul_test_npc", SearchBudget.ticks(32));
            if (target.isEmpty()) {
                throw new IllegalStateException("the seeded placement row did not resolve");
            }
            MarkerTarget found = target.get();
            if (!dimension.contentEquals(found.dimension().toString())) {
                throw new IllegalStateException("wrong dimension: " + found.dimension());
            }
            if (!new BlockPos(100, 64, -200).equals(found.pos())) {
                throw new IllegalStateException("wrong position: " + found.pos());
            }
        } catch (IOException failure) {
            throw new IllegalStateException("could not seed the placements file", failure);
        } finally {
            QuestMarkerGameTests.restore(file, original);
        }
        helper.succeed();
    }

    /**
     * The production service sends the anchor once, re-searches after a
     * teleport the loader publishes no event for, follows an objective
     * change to its new anchor, and clears on arrival.
     */
    @GameTest(template = "empty")
    public static void marker_service_syncs_once_then_on_change_then_clears(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "overhaul-marker-service"));
        QuestMarkerService service = new QuestMarkerService(() -> true,
                System::currentTimeMillis);
        List<MarkerPacketS2C> sent = new ArrayList<>();
        AtomicInteger searches = new AtomicInteger();
        ObjectiveTargets targets = new DmzObjectiveTargets();
        QuestObjective[] objectives = {
            new CoordsObjective(new BlockPos(10000, 70, -10000), 4),
            new CoordsObjective(new BlockPos(-2000, 64, 3000), 4)};
        int[] index = {0};
        Supplier<Optional<ObjectivePlan>> plan = () -> ObjectivePlan.of(
                "overhaul_gametest_marker", index[0], objectives[index[0]], true,
                budget -> {
                    searches.incrementAndGet();
                    return ObjectiveDispatch.resolve(targets, player,
                            objectives[index[0]], budget);
                },
                target -> QuestLocationHelper.isLocationConditionMet(player,
                        objectives[index[0]]));

        QuestMarkerGameTests.sync(service, player, plan, sent);
        if (sent.size() != 1) {
            throw new IllegalStateException("expected the first marker, got " + sent.size());
        }
        MarkerPacketS2C first = sent.get(0);
        if (first.x() != 10000.0D || first.y() != 70.0D || first.z() != -10000.0D) {
            throw new IllegalStateException("the marker points at the wrong anchor: " + first);
        }
        if (!"COORDS".equals(first.hint())) {
            throw new IllegalStateException("the hint does not name the kind: " + first.hint());
        }
        if (first.label().isBlank()) {
            throw new IllegalStateException("the marker carries no label");
        }
        if (!level.dimension().location().toString().contentEquals(
                first.dimension().toString())) {
            throw new IllegalStateException("the marker names the wrong dimension");
        }

        QuestMarkerGameTests.refresh(service);
        QuestMarkerGameTests.sync(service, player, plan, sent);
        if (sent.size() != 1 || searches.get() != 1) {
            throw new IllegalStateException(
                    "an unchanged answer must not be searched or sent again");
        }

        player.setPos(player.getX() + 500.0D, player.getY(), player.getZ() + 500.0D);
        QuestMarkerGameTests.sync(service, player, plan, sent);
        QuestMarkerGameTests.refresh(service);
        QuestMarkerGameTests.sync(service, player, plan, sent);
        if (searches.get() != 2) {
            throw new IllegalStateException("a teleport must drop the cache, searches="
                    + searches.get());
        }
        if (sent.size() != 1) {
            throw new IllegalStateException("the unchanged answer was re-sent");
        }

        index[0] = 1;
        QuestMarkerGameTests.refresh(service);
        QuestMarkerGameTests.sync(service, player, plan, sent);
        if (sent.size() != 2) {
            throw new IllegalStateException("expected the second marker, got " + sent.size());
        }
        MarkerPacketS2C second = sent.get(1);
        if (second.x() != -2000.0D || second.y() != 64.0D || second.z() != 3000.0D) {
            throw new IllegalStateException("the second marker points wrong: " + second);
        }

        player.setPos(-2000.0D, 64.0D, 3000.0D);
        QuestMarkerGameTests.refresh(service);
        QuestMarkerGameTests.sync(service, player, plan, sent);
        if (sent.size() != 3) {
            throw new IllegalStateException("expected a clear, got " + sent.size());
        }
        MarkerPacketS2C clear = sent.get(2);
        if (!clear.label().isEmpty() || clear.x() != 0.0D || !clear.hint().isEmpty()) {
            throw new IllegalStateException("arrival did not send a clear: " + clear);
        }
        helper.succeed();
    }

    /**
     * The route planner reads DragonMine Z's live pod registry (issue
     * #30): a fresh player chains to the always-open worlds, a
     * quest-locked world never appears in a chain, and a same-dimension
     * target needs no route at all.
     */
    @GameTest(template = "empty")
    public static void route_planner_reads_the_live_destination_data(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "overhaul-route-test"));
        String state = RoutePlanner.unlockState(player);
        if (!state.contains("overworld|") || !state.contains("namek|")) {
            throw new IllegalStateException(
                    "the always-open worlds must unlock for a fresh player: " + state);
        }
        if (state.contains("demon_realm|")) {
            throw new IllegalStateException(
                    "a quest-locked world must stay locked: " + state);
        }

        MarkerTarget away = new MarkerTarget(new ResourceLocation("dragonminez:namek"),
                BlockPos.ZERO);
        List<RouteHopS2C.Hop> there = RoutePlanner.hopsFor(player, away);
        if (there.size() != 1 || !"dragonminez:namek".equals(there.get(0).dimension())) {
            throw new IllegalStateException(
                    "expected a single hop to the always-open world: " + there);
        }
        if (there.get(0).name().isBlank()) {
            throw new IllegalStateException("the hop must carry DragonMine Z's name");
        }

        MarkerTarget home = new MarkerTarget(level.dimension().location(),
                BlockPos.ZERO);
        if (!RoutePlanner.hopsFor(player, home).isEmpty()) {
            throw new IllegalStateException(
                    "a same-dimension target needs no pod route");
        }
        helper.succeed();
    }

    /**
     * With DMZ Sparking absent from the gametest runtime the story
     * bridge reads nothing (issue #31): the loader guard answers before
     * the tracker class is ever touched, and the marker falls back to
     * the tracked quest.
     */
    @GameTest(template = "empty")
    public static void story_bridge_guard_holds_without_sparking(
            GameTestHelper helper) {
        if (ModList.get().isLoaded("dmzsparking")) {
            throw new IllegalStateException(
                    "the gametest runtime must not carry dmzsparking");
        }
        AtomicInteger reads = new AtomicInteger();
        Optional<ObjectivePlan> story = StoryBridge.read(
                OverhaulConfig.storyBridgeEnabled(),
                () -> ModList.get().isLoaded("dmzsparking"),
                () -> {
                    reads.incrementAndGet();
                    return Optional.empty();
                });
        if (story.isPresent() || reads.get() != 0) {
            throw new IllegalStateException(
                    "an absent mod must never be read, reads=" + reads.get());
        }
        helper.succeed();
    }

    private static void sync(QuestMarkerService service, ServerPlayer player,
            Supplier<Optional<ObjectivePlan>> plan, List<MarkerPacketS2C> sent) {
        service.sync(player.getUUID(), player.level().dimension().location(),
                player.blockPosition(), plan, sent::add);
    }

    private static void refresh(QuestMarkerService service) {
        for (int tick = 0; tick <= OverhaulConfig.markersRefreshIntervalTicks(); tick++) {
            service.onTick();
        }
    }

    private static void restore(Path file, byte[] original) {
        try {
            if (original == null) {
                Files.deleteIfExists(file);
            } else {
                Files.write(file, original);
            }
        } catch (IOException failure) {
            throw new IllegalStateException("could not restore the placements file", failure);
        }
    }
}
//?}
