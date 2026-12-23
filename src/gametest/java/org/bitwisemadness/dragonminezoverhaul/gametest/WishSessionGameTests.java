//? if forge {
package org.bitwisemadness.dragonminezoverhaul.gametest;

import com.dragonminez.common.dragonball.DragonDefinition;
import com.dragonminez.common.init.MainEntities;
import com.dragonminez.common.init.entities.dragon.DragonWishEntity;
import com.dragonminez.common.network.C2S.GrantWishC2S;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.wish.Wish;
import com.dragonminez.common.wish.WishManager;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import org.bitwisemadness.dragonminezoverhaul.DragonMineZOverhaul;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.BallSet;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DbCooldowns;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishDecision;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishOwner;

/**
 * The wish session, driven end to end (charter issue #36 step 4, issue
 * #40): a real {@link GrantWishC2S} packet runs through the production
 * guard mixin chain on a real server, so the spend rules are proved
 * where they live - one confirmed multi-wish session starts exactly one
 * cooldown, and a rejected selection starts none. With the gate-proof
 * switch ({@code -PbdbJar}) the same packets run through Better Dragon
 * Balls' validation chain as well, which is the boot-log evidence the
 * issue asks for.
 *
 * <p>The harness never joins its player (no login event, no character),
 * so it writes the dragon's ownership claim itself - the same tag the
 * production summon path writes once an identity resolves. Without the
 * claim the production identity source would pend every wish here.</p>
 */
@GameTestHolder(DragonMineZOverhaul.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WishSessionGameTests {

    /** How many targetless wishes a session may carry (Porunga's cap). */
    private static final int WISH_LIMIT = 3;

    /** Slack for "one full timer" assertions against the realtime clock. */
    private static final long CLOCK_SLACK_MILLIS = 5_000L;

    private WishSessionGameTests() {
    }

    /**
     * A supported multi-wish session spends exactly one cooldown: one
     * packet, three picks, one grant, and afterwards the account is
     * blocked with a single full timer - not one per pick.
     */
    @GameTest(template = "empty")
    public static void multi_wish_session_spends_one_cooldown(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = WishSessionGameTests.wisher(level);
        DragonWishEntity dragon = WishSessionGameTests.summon(level, player);
        DbCooldowns service = WishSessionGameTests.service();
        WishDecision before = service.checkWish(BallSet.NAMEK, player.getUUID(),
                "");
        if (!before.ready() || before.ticket() == null) {
            throw new IllegalStateException("a fresh account must be ready, got "
                    + before.state());
        }

        WishSessionGameTests.grant(player, dragon,
                WishSessionGameTests.picks(dragon));

        if (!dragon.hasGrantedWish()) {
            throw new IllegalStateException(
                    "a valid multi-wish selection must grant");
        }
        WishDecision after = service.checkWish(BallSet.NAMEK, player.getUUID(),
                "");
        if (!after.blocked()) {
            throw new IllegalStateException(
                    "one confirmed session must start one cooldown, got "
                            + after.state());
        }
        long duration = service.currentDuration(BallSet.NAMEK);
        if (after.remainingMillis() < duration - WishSessionGameTests.CLOCK_SLACK_MILLIS) {
            throw new IllegalStateException("the session must spend one timer,"
                    + " not one per pick: " + after.remainingMillis() + " of "
                    + duration);
        }
        if (after.remainingMillis() > duration) {
            throw new IllegalStateException("no spend may exceed the set's"
                    + " duration, got " + after.remainingMillis());
        }
        helper.succeed();
    }

    /**
     * A rejected selection spends none: an out-of-range selection leaves
     * the grant body before its grant point (the wish stays ungranted and
     * the account still free), and after a wish is granted a further
     * selection is blocked by the guard without touching the live timer.
     */
    @GameTest(template = "empty")
    public static void rejected_selection_spends_none(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = WishSessionGameTests.wisher(level);
        DragonWishEntity dragon = WishSessionGameTests.summon(level, player);
        DbCooldowns service = WishSessionGameTests.service();

        // A selection no wish resolves to: the grant body returns before
        // its grant point, so nothing may be spent.
        WishSessionGameTests.grant(player, dragon, List.of(99));
        if (dragon.hasGrantedWish()) {
            throw new IllegalStateException(
                    "an unresolvable selection must not grant");
        }
        WishDecision stillFree = service.checkWish(BallSet.NAMEK,
                player.getUUID(), "");
        if (!stillFree.ready() || stillFree.ticket() == null) {
            throw new IllegalStateException("a rejected selection must spend"
                    + " nothing, got " + stillFree.state() + " with "
                    + stillFree.remainingMillis() + " left");
        }

        // The same account then wishes, and the live timer answers the
        // next selection with the guard's rejection - no second spend.
        WishSessionGameTests.grant(player, dragon,
                WishSessionGameTests.picks(dragon));
        if (!dragon.hasGrantedWish()) {
            throw new IllegalStateException("the valid selection must grant");
        }
        WishDecision blocked = service.checkWish(BallSet.NAMEK,
                player.getUUID(), "");
        if (!blocked.blocked()) {
            throw new IllegalStateException("the granted wish must start the"
                    + " timer, got " + blocked.state());
        }
        long remaining = blocked.remainingMillis();

        DragonWishEntity again = WishSessionGameTests.summon(level, player);
        WishSessionGameTests.grant(player, again,
                WishSessionGameTests.picks(again));
        if (again.hasGrantedWish()) {
            throw new IllegalStateException(
                    "a live cooldown must block the next selection");
        }
        WishDecision after = service.checkWish(BallSet.NAMEK, player.getUUID(),
                "");
        if (after.remainingMillis() > remaining) {
            throw new IllegalStateException("the rejected selection must not"
                    + " touch the live timer, went " + remaining + " -> "
                    + after.remainingMillis());
        }
        if (remaining - after.remainingMillis()
                > WishSessionGameTests.CLOCK_SLACK_MILLIS) {
            throw new IllegalStateException("the live timer must only age, went "
                    + remaining + " -> " + after.remainingMillis());
        }
        helper.succeed();
    }

    /**
     * The production service the mixins consult.
     *
     * @return the installed wish-cooldown service
     */
    private static DbCooldowns service() {
        DbCooldowns service = DbCooldowns.getInstance();
        if (service == null) {
            throw new IllegalStateException("the cooldown service is not installed");
        }
        return service;
    }

    /**
     * A player who will never join: a real server player (the guard reads
     * its level and uuid) with a wired packet listener so a packet context
     * can name it as the sender, and a created-character status so
     * DragonMineZ's own grant checks pass.
     *
     * @param level the level the player belongs to
     * @return the player, never placed in the world
     */
    private static ServerPlayer wisher(ServerLevel level) {
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "overhaul-wish-test"));
        new ServerGamePacketListenerImpl(level.getServer(),
                new Connection(PacketFlow.SERVERBOUND), player);
        StatsData data = player.getCapability(StatsCapability.INSTANCE)
                .resolve()
                .orElseThrow(() -> new IllegalStateException(
                        "StatsData capability missing"));
        data.getStatus().setHasCreatedCharacter(true);
        data.getStatus().setAlive(true);
        return player;
    }

    /**
     * A Porunga at the player's feet, owned by them and claimed for their
     * account - the claim the production summon path writes once an
     * identity resolves.
     *
     * @param level the level to summon into
     * @param player the owner
     * @return the summoned dragon
     */
    private static DragonWishEntity summon(ServerLevel level,
            ServerPlayer player) {
        DragonWishEntity dragon = new DragonWishEntity(
                MainEntities.PORUNGA.get(), level, "porunga");
        dragon.setPos(player.position());
        dragon.setOwnerName(player.getName().getString());
        dragon.setDragonDefinitionId("porunga");
        level.addFreshEntity(dragon);
        dragon.getPersistentData().putString(WishOwner.TAG,
                player.getUUID().toString());
        return dragon;
    }

    /**
     * The session's picks: up to Porunga's limit, the earliest wishes
     * that resolve without targets.
     *
     * @param dragon the dragon being wished on
     * @return the selected wish indices
     */
    private static List<Integer> picks(DragonWishEntity dragon) {
        DragonDefinition definition = dragon.getDragonDefinition();
        List<Wish> wishes = WishManager.getAllWishes()
                .get(definition.getWishScreenId());
        if (wishes == null || wishes.isEmpty()) {
            throw new IllegalStateException("Porunga must carry a wish list");
        }
        List<Integer> picks = new ArrayList<>();
        for (int index = 0; index < wishes.size()
                && picks.size() < WishSessionGameTests.WISH_LIMIT; index++) {
            if (wishes.get(index).getMaxTargets() == 0) {
                picks.add(index);
            }
        }
        if (picks.size() < 2) {
            throw new IllegalStateException("a multi-wish session needs at"
                    + " least two targetless wishes, Porunga offers "
                    + picks.size());
        }
        return picks;
    }

    /**
     * Sends one grant packet through the real handle path: the packet's
     * own enqueueWork runs inline on the server thread, so by the time
     * this returns the guard chain and the grant body have both run.
     *
     * @param player the sender
     * @param dragon the dragon to wish on
     * @param picks the selected wish indices
     */
    private static void grant(ServerPlayer player, DragonWishEntity dragon,
            List<Integer> picks) {
        DragonDefinition definition = dragon.getDragonDefinition();
        new GrantWishC2S(dragon.getId(), definition.getWishScreenId(), picks,
                List.of()).handle(() -> WishSessionGameTests.context(player));
    }

    /**
     * Builds a play-to-server network context whose sender is the given
     * player: the packet listener the harness wired for the player is the
     * context's connection's listener, which is exactly where
     * {@code getSender} looks.
     *
     * @param player the sender the context must answer with
     * @return the context
     */
    private static NetworkEvent.Context context(ServerPlayer player) {
        Connection connection = player.connection.connection;
        Constructor<NetworkEvent.Context> ctor;
        try {
            ctor = NetworkEvent.Context.class.getDeclaredConstructor(
                    Connection.class, NetworkDirection.class, int.class);
            ctor.setAccessible(true);
            return ctor.newInstance(connection, NetworkDirection.PLAY_TO_SERVER,
                    0);
        } catch (ReflectiveOperationException broken) {
            throw new IllegalStateException(
                    "could not build a network context for the harness",
                    broken);
        }
    }
}
//?}
