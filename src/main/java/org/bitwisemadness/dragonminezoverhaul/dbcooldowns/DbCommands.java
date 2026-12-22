//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

/**
 * The {@code /dragonball} command tree (charter issue #36 step 3), with
 * the {@code /dbcooldown} alias. The shape, the duration syntax, the
 * destructive confirm step and the permission level are the source mod's,
 * observed from its shipped bytecode: the root requires permission level
 * 2 and every subcommand inherits that gate. Feedback travels through
 * lang keys; the SUPER set answers its provider-gated message in this
 * pack, where no Super provider ships.
 */
public final class DbCommands {

    /** The permission level the source mod's root node requires. */
    public static final int PERMISSION_LEVEL = 2;

    /** The alias the source mod registers beside the root literal. */
    public static final String ALIAS = "dbcooldown";

    /** The duration spellings the set argument suggests. */
    private static final List<String> DURATION_SUGGESTIONS = List.of(
            "5m", "30m", "1h", "2h", "12h", "24h", "48h", "72h", "1d", "2d", "3d");

    /** The duration spellings the issue documents as additionally accepted. */
    private static final List<String> DURATION_EXTRAS = List.of("30s", "1d12h");

    /** The lang root every feedback key lives under. */
    static final String LANG = "commands.dragonminez_overhaul.dbcooldowns";

    private DbCommands() {
    }

    /**
     * Registers the tree and its alias on a server dispatcher (the
     * {@code RegisterCommandsEvent} handler).
     *
     * @param dispatcher the server's command dispatcher
     * @return the registered root node
     */
    public static LiteralCommandNode<CommandSourceStack> register(
            CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralCommandNode<CommandSourceStack> root = dispatcher.register(tree());
        LiteralArgumentBuilder<CommandSourceStack> alias =
                Commands.literal(ALIAS).requires(
                        source -> source.hasPermission(PERMISSION_LEVEL));
        alias.redirect(root);
        dispatcher.register(alias);
        return root;
    }

    /**
     * The forge listener: registers the tree when a server builds its
     * dispatcher.
     *
     * @param event the command registration event
     */
    public static void onRegisterCommands(
            net.minecraftforge.event.RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    /**
     * Builds the permission-gated tree. Exposed for the suite, which pins
     * the shape and the gate by parsing it against a permissive source -
     * execution needs a live server and stays with the gametest boot
     * proof.
     *
     * @return the root node, ready to register
     */
    public static LiteralArgumentBuilder<CommandSourceStack> tree() {
        LiteralArgumentBuilder<CommandSourceStack> root =
                Commands.literal("dragonball").requires(
                        source -> source.hasPermission(PERMISSION_LEVEL));
        LiteralArgumentBuilder<CommandSourceStack> cooldown =
                Commands.literal("cooldown");
        LiteralArgumentBuilder<CommandSourceStack> duration =
                Commands.literal("duration");
        for (BallSet set : BallSet.values()) {
            cooldown.then(readNode("get", set, DbCommands::cooldownGet, true));
            cooldown.then(resetNode(set));
            cooldown.then(durationSetNode(set, DbCommands::cooldownSet, true));
            duration.then(readNode("get", set, DbCommands::durationGet, false));
            duration.then(durationSetNode(set, DbCommands::durationPin, false));
        }
        LiteralArgumentBuilder<CommandSourceStack> resetAll =
                Commands.literal("reset")
                        .then(Commands.literal("all")
                                .executes(DbCommands::confirmHint)
                                .then(Commands.literal("confirm")
                                        .executes(DbCommands::resetAll)));
        cooldown.then(resetAll);
        root.then(cooldown);
        root.then(duration);
        root.then(modeNode("scope", Scope.PERSONAL, Scope.SHARED));
        root.then(modeNode("timemode", TimeMode.REALTIME, TimeMode.PLAYTIME));
        root.then(Commands.literal("modes").executes(DbCommands::showModes));
        root.then(profileNode());
        return root;
    }

    /**
     * A read: the bare set answers for the executing player, or a target's.
     * The cooldown subtree offers the optional target; the duration
     * subtree, which reads a global pin, does not.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> readNode(
            String action, BallSet set, SetCommand command, boolean withPlayer) {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(action);
        LiteralArgumentBuilder<CommandSourceStack> setLiteral =
                Commands.literal(set.key)
                        .executes(source -> command.run(source, set, null));
        if (withPlayer) {
            setLiteral.then(Commands.argument("player", EntityArgument.player())
                    .executes(source -> command.run(source, set,
                            EntityArgument.getPlayer(source, "player"))));
        }
        node.then(setLiteral);
        return node;
    }

    /**
     * A destructive reset: the bare set (and the target form) asks for the
     * explicit confirm child first, per the source mod's confirmation flow.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> resetNode(
            BallSet set) {
        LiteralArgumentBuilder<CommandSourceStack> setLiteral =
                Commands.literal(set.key).executes(DbCommands::confirmHint);
        setLiteral.then(Commands.literal("confirm")
                .executes(source -> cooldownReset(source, set, null)));
        RequiredArgumentBuilder<CommandSourceStack, EntitySelector> target =
                Commands.argument("player", EntityArgument.player())
                        .executes(DbCommands::confirmHint)
                        .then(Commands.literal("confirm")
                                .executes(source -> cooldownReset(source, set,
                                        EntityArgument.getPlayer(source,
                                                "player"))));
        setLiteral.then(target);
        return Commands.literal("reset").then(setLiteral);
    }

    /**
     * A duration write: {@code set <duration> [player]} with the source's
     * suggestion list, the optional target only on the cooldown subtree.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> durationSetNode(
            BallSet set, DurationCommand command, boolean withPlayer) {
        LiteralArgumentBuilder<CommandSourceStack> setLiteral =
                Commands.literal(set.key);
        RequiredArgumentBuilder<CommandSourceStack, String> duration =
                Commands.argument("duration", StringArgumentType.string())
                        .suggests((context, builder) -> suggestDurations(builder))
                        .executes(source -> command.run(source, set,
                                StringArgumentType.getString(source, "duration"),
                                null));
        if (withPlayer) {
            duration.then(Commands.argument("player", EntityArgument.player())
                    .executes(source -> command.run(source, set,
                            StringArgumentType.getString(source, "duration"),
                            EntityArgument.getPlayer(source, "player"))));
        }
        setLiteral.then(duration);
        return Commands.literal("set").then(setLiteral);
    }

    /** The scope and timemode nodes: bare shows the modes, children set. */
    private static LiteralArgumentBuilder<CommandSourceStack> modeNode(
            String name, Enum<?> first, Enum<?> second) {
        LiteralArgumentBuilder<CommandSourceStack> node =
                Commands.literal(name).executes(DbCommands::showModes);
        node.then(Commands.literal(first.name().toLowerCase(Locale.ROOT))
                .executes(source -> setMode(source, first)));
        node.then(Commands.literal(second.name().toLowerCase(Locale.ROOT))
                .executes(source -> setMode(source, second)));
        return node;
    }

    /**
     * The source mod's profile subtree: a target player, its per-set
     * identity maintenance behind the confirm step, and the account-wide
     * clear. The character-assign branch ships but answers the
     * no-provider message - the pack carries no character provider.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> profileNode() {
        LiteralArgumentBuilder<CommandSourceStack> profile =
                Commands.literal("profile");
        RequiredArgumentBuilder<CommandSourceStack, EntitySelector> player =
                Commands.argument("player", EntityArgument.player())
                        .executes(DbCommands::profileInspect);
        LiteralArgumentBuilder<CommandSourceStack> clear =
                Commands.literal("clear");
        LiteralArgumentBuilder<CommandSourceStack> assign =
                Commands.literal("assign");
        for (BallSet set : BallSet.values()) {
            clear.then(identityChangeNode(set, DbCommands::profileClear));
            assign.then(identityChangeNode(set, DbCommands::profileAssign));
        }
        player.then(clear);
        player.then(assign);
        player.then(Commands.literal("clear-all")
                .executes(DbCommands::confirmHint)
                .then(Commands.literal("confirm")
                        .executes(DbCommands::profileClearAll)));
        profile.then(player);
        return profile;
    }

    /**
     * {@code <set> identity <word>} with the source mod's confirm step on
     * the word node: bare asks for confirmation, {@code confirm} runs.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> identityChangeNode(
            BallSet set, ProfileCommand command) {
        LiteralArgumentBuilder<CommandSourceStack> setLiteral =
                Commands.literal(set.key);
        setLiteral.then(Commands.argument("identity", StringArgumentType.word())
                .executes(DbCommands::confirmHint)
                .then(Commands.literal("confirm")
                        .executes(source -> command.run(source, set))));
        return setLiteral;
    }

    // ---- execution -------------------------------------------------------

    private static int cooldownGet(CommandContext<CommandSourceStack> source,
            BallSet set, ServerPlayer target) {
        if (!superAllowed(source, set)) {
            return 0;
        }
        UUID player = playerFor(source, target);
        if (player == null) {
            return 0;
        }
        long remaining = service().remainingFor(set, player);
        Component line = remaining <= 0L
                ? translatable(key("free"), setDisplay(set))
                : translatable(key("remaining"), setDisplay(set),
                        CooldownText.format(remaining));
        ServerPlayer to = target;
        if (to == null && source.getSource().getEntity() instanceof ServerPlayer self) {
            to = self;
        }
        if (to == null) {
            source.getSource().sendSuccess(() -> line, false);
        } else {
            to.sendSystemMessage(line);
            if (target != null && source.getSource().getEntity() != target) {
                source.getSource().sendSuccess(() -> line, false);
            }
        }
        return 1;
    }

    private static int cooldownReset(CommandContext<CommandSourceStack> source,
            BallSet set, ServerPlayer target) {
        if (!superAllowed(source, set)) {
            return 0;
        }
        UUID player = playerFor(source, target);
        if (player == null) {
            return 0;
        }
        service().resetFor(set, player);
        source.getSource().sendSuccess(() -> translatable(key("reset"),
                setDisplay(set)), true);
        return 1;
    }

    private static int cooldownSet(CommandContext<CommandSourceStack> source,
            BallSet set, String text, ServerPlayer target) {
        if (!superAllowed(source, set)) {
            return 0;
        }
        UUID player = playerFor(source, target);
        if (player == null) {
            return 0;
        }
        long millis = parseOrComplain(source, text);
        if (millis < 0L) {
            return 0;
        }
        service().startFor(set, player, millis);
        source.getSource().sendSuccess(() -> translatable(key("set"),
                setDisplay(set), DurationParser.format(millis)), true);
        return 1;
    }

    private static int resetAll(CommandContext<CommandSourceStack> source)
            throws CommandSyntaxException {
        if (!superAllowed(source, null)) {
            return 0;
        }
        service().resetAll();
        source.getSource().sendSuccess(() -> translatable(key("reset_all")), true);
        return 1;
    }

    private static int durationGet(CommandContext<CommandSourceStack> source,
            BallSet set, ServerPlayer target) {
        if (!superAllowed(source, set)) {
            return 0;
        }
        Long pinned = service().pinnedDuration(set);
        Component line = pinned == null
                ? translatable(key("duration_default"), setDisplay(set),
                        CooldownText.format(service().currentDuration(set)))
                : translatable(key("duration_pinned"), setDisplay(set),
                        CooldownText.format(pinned));
        source.getSource().sendSuccess(() -> line, false);
        return 1;
    }

    private static int durationPin(CommandContext<CommandSourceStack> source,
            BallSet set, String text, ServerPlayer target) {
        if (!superAllowed(source, set)) {
            return 0;
        }
        long millis = parseOrComplain(source, text);
        if (millis < 0L) {
            return 0;
        }
        service().pinDuration(set, millis);
        source.getSource().sendSuccess(() -> translatable(key("duration_set"),
                setDisplay(set), DurationParser.format(millis)), true);
        return 1;
    }

    /**
     * A scope or time mode switch: the source mod re-applies the pair
     * even when unchanged and always answers with the current modes line.
     */
    private static int setMode(CommandContext<CommandSourceStack> source,
            Enum<?> mode) {
        DbCooldowns service = service();
        if (mode instanceof Scope scope) {
            service.switchScope(scope);
        } else {
            service.switchTimeMode((TimeMode) mode);
        }
        source.getSource().sendSuccess(() -> translatable(key("modes"),
                service.scope().name().toLowerCase(Locale.ROOT),
                service.timeMode().name().toLowerCase(Locale.ROOT)), true);
        return 1;
    }

    private static int showModes(CommandContext<CommandSourceStack> source) {
        DbCooldowns service = service();
        source.getSource().sendSuccess(() -> translatable(key("modes"),
                service.scope().name().toLowerCase(Locale.ROOT),
                service.timeMode().name().toLowerCase(Locale.ROOT)), false);
        return 1;
    }

    /**
     * The profile inspect: the identity answer, the current modes, and
     * every set's timer for the target player.
     */
    private static int profileInspect(CommandContext<CommandSourceStack> source)
            throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(source, "player");
        DbCooldowns service = service();
        source.getSource().sendSuccess(() -> translatable(key("identity"),
                org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig
                        .personalCooldownScope().toLowerCase(Locale.ROOT)),
                false);
        source.getSource().sendSuccess(() -> translatable(key("inspect"),
                service.scope().name().toLowerCase(Locale.ROOT),
                service.timeMode().name().toLowerCase(Locale.ROOT)), false);
        for (BallSet set : BallSet.values()) {
            long remaining = service.remainingFor(set, player.getUUID());
            Component line = remaining <= 0L
                    ? translatable(key("free"), setDisplay(set))
                    : translatable(key("remaining"), setDisplay(set),
                            CooldownText.format(remaining));
            source.getSource().sendSuccess(() -> line, false);
        }
        return 1;
    }

    /**
     * Clears one set's timer for the target player. Personal scope and a
     * known identity are the source mod's preconditions; the account
     * identity is the only one this pack can resolve.
     */
    private static int profileClear(CommandContext<CommandSourceStack> source,
            BallSet set) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(source, "player");
        if (!profileScopeOk(source)) {
            return 0;
        }
        String identity = StringArgumentType.getString(source, "identity");
        if (!"account".equals(identity)) {
            source.getSource().sendFailure(translatable(key("nochange")));
            return 0;
        }
        service().resetFor(set, player.getUUID());
        source.getSource().sendSuccess(() -> translatable(
                key("profile_cleared_set"), setDisplay(set),
                player.getDisplayName()), true);
        return 1;
    }

    /**
     * The character-assign branch: document-disabled in this pack, which
     * ships no character provider.
     */
    private static int profileAssign(CommandContext<CommandSourceStack> source,
            BallSet set) throws CommandSyntaxException {
        EntityArgument.getPlayer(source, "player");
        if (!profileScopeOk(source)) {
            return 0;
        }
        source.getSource().sendFailure(translatable(key("no_provider")));
        return 0;
    }

    /** Clears every set's timer for the target player. */
    private static int profileClearAll(CommandContext<CommandSourceStack> source)
            throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(source, "player");
        if (!profileScopeOk(source)) {
            return 0;
        }
        service().resetAccount(player.getUUID());
        source.getSource().sendSuccess(() -> translatable(
                key("profile_cleared_all"), player.getDisplayName()), true);
        return 1;
    }

    /** Personal scope only, per the source mod's profile preconditions. */
    private static boolean profileScopeOk(CommandContext<CommandSourceStack> source) {
        if (service().scope() == Scope.PERSONAL) {
            return true;
        }
        source.getSource().sendFailure(translatable(key("nochange")));
        return false;
    }

    private static int confirmHint(CommandContext<CommandSourceStack> source) {
        source.getSource().sendFailure(translatable(key("confirm")));
        return 0;
    }

    // ---- helpers ---------------------------------------------------------

    private static DbCooldowns service() {
        return Objects.requireNonNull(DbCooldowns.getInstance(),
                "cooldown service not installed");
    }

    private static UUID playerFor(CommandContext<CommandSourceStack> source,
            ServerPlayer target) {
        if (target != null) {
            return target.getUUID();
        }
        if (source.getSource().getEntity() instanceof ServerPlayer player) {
            return player.getUUID();
        }
        if (service().scope() == Scope.PERSONAL) {
            source.getSource().sendFailure(translatable(key("personal_console")));
            return null;
        }
        return new UUID(0L, 0L);
    }

    /** The provider gate on Super operations; false reports the refusal. */
    private static boolean superAllowed(CommandContext<CommandSourceStack> source,
            BallSet set) {
        boolean gated = set == null || set == BallSet.SUPER;
        if (gated && !superProviderPresent()) {
            source.getSource().sendFailure(translatable(key("super_provider")));
            return false;
        }
        return true;
    }

    private static boolean superProviderPresent() {
        return ModList.get().isLoaded("noeabosses")
                || ModList.get().isLoaded("dmzplus")
                || ModList.get().isLoaded("dmzultra");
    }

    /** Parses a duration; a negative answer means the failure was reported. */
    private static long parseOrComplain(CommandContext<CommandSourceStack> source,
            String text) {
        try {
            return DurationParser.parse(text);
        } catch (IllegalArgumentException invalid) {
            source.getSource().sendFailure(translatable(key("invalid_duration")));
            return -1L;
        }
    }

    private static Component translatable(String key, Object... args) {
        return Component.translatable(key, args);
    }

    private static String key(String suffix) {
        return LANG + "." + suffix;
    }

    private static Component setDisplay(BallSet set) {
        return Component.translatable(LANG + ".set." + set.key);
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions>
            suggestDurations(SuggestionsBuilder builder) {
        for (String suggestion : DURATION_SUGGESTIONS) {
            builder.suggest(suggestion);
        }
        for (String extra : DURATION_EXTRAS) {
            builder.suggest(extra);
        }
        return builder.buildFuture();
    }

    private interface SetCommand {
        int run(CommandContext<CommandSourceStack> source, BallSet set,
                ServerPlayer target) throws CommandSyntaxException;
    }

    private interface DurationCommand {
        int run(CommandContext<CommandSourceStack> source, BallSet set,
                String text, ServerPlayer target) throws CommandSyntaxException;
    }

    private interface ProfileCommand {
        int run(CommandContext<CommandSourceStack> source, BallSet set)
                throws CommandSyntaxException;
    }
}
//?}
