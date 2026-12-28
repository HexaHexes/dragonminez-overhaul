//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;

/**
 * The {@code /bptp} command tree (charter issue #42, step 5; the shape
 * and the flows absorbed clean-room from the Battle Power TP
 * Multiplier's shipped bytecode - permission level pinned at 2, the
 * same gate its root node carries).
 *
 * <p>Every settings mutation flows through {@link #apply}: apply the
 * change to the current settings, reject invalid anchors with the
 * source's error text, persist into the config, resync every online
 * player's view and answer with the new preset line. The balance
 * subtree mutates the balance-fix knobs the same way. Changes take
 * effect immediately for online players - the source's save-and-sync
 * flow, not a restart.</p>
 */
public final class BpCommands {

    /** The permission level the source's root node requires. */
    public static final int PERMISSION_LEVEL = 2;

    private static final String INVALID =
            "Invalid: 0 < low BP < mid BP < target BP; 1 < low multiplier"
                    + " < mid multiplier < target multiplier; cap = 0 or"
                    + " >= 1; all finite.";

    private BpCommands() {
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
     * Registers the tree.
     *
     * @param dispatcher the server's command dispatcher
     * @return the registered root node
     */
    public static LiteralCommandNode<CommandSourceStack> register(
            CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root =
                Commands.literal("bptp").requires(
                        source -> source.hasPermission(PERMISSION_LEVEL));
        root.executes(context -> status(context.getSource()));
        root.then(Commands.literal("status").executes(
                context -> status(context.getSource())));
        root.then(change("preset",
                Commands.literal("balanced"),
                settings -> BattlePowerSettings.BALANCED));
        root.then(change("preset", Commands.literal("legacy"),
                settings -> settings.modes(
                        BattlePowerSource.CURRENT_FORM,
                        BattlePowerCurve.LEGACY_LINEAR,
                        BattlePowerStacking.MULTIPLICATIVE)));
        root.then(change("source", Commands.literal("base"),
                settings -> settings.modes(BattlePowerSource.BASE_FORM,
                        settings.curve(), settings.stacking())));
        root.then(change("source", Commands.literal("current"),
                settings -> settings.modes(BattlePowerSource.CURRENT_FORM,
                        settings.curve(), settings.stacking())));
        root.then(change("transformations", Commands.literal("off"),
                settings -> settings.modes(BattlePowerSource.BASE_FORM,
                        settings.curve(), settings.stacking())));
        root.then(change("transformations", Commands.literal("on"),
                settings -> settings.modes(BattlePowerSource.CURRENT_FORM,
                        settings.curve(), settings.stacking())));
        root.then(change("curve", Commands.literal("progressive"),
                settings -> settings.modes(settings.source(),
                        BattlePowerCurve.PROGRESSIVE_POWER,
                        settings.stacking())));
        root.then(change("stacking", Commands.literal("additive"),
                settings -> settings.modes(settings.source(),
                        settings.curve(), BattlePowerStacking.ADDITIVE)));
        root.then(change("stacking", Commands.literal("multiplicative"),
                settings -> settings.modes(settings.source(),
                        settings.curve(),
                        BattlePowerStacking.MULTIPLICATIVE)));
        root.then(Commands.literal("maxMultiplier")
                .then(Commands.argument("value",
                                DoubleArgumentType.doubleArg(0.0D))
                        .executes(context -> apply(context.getSource(),
                                settings -> settings.number(6,
                                        DoubleArgumentType.getDouble(context,
                                                "value"))))));
        root.then(balance());
        return dispatcher.register(root);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> change(
            String literal, LiteralArgumentBuilder<CommandSourceStack> child,
            java.util.function.UnaryOperator<BattlePowerSettings> change) {
        return Commands.literal(literal).then(child.executes(
                context -> apply(context.getSource(), change)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> balance() {
        LiteralArgumentBuilder<CommandSourceStack> balance =
                Commands.literal("balance");
        balance.executes(context -> balanceStatus(context.getSource()));
        balance.then(Commands.literal("status").executes(
                context -> balanceStatus(context.getSource())));
        balance.then(Commands.literal("enable").executes(
                context -> setBalanceEnabled(context.getSource(), true)));
        balance.then(Commands.literal("disable").executes(
                context -> setBalanceEnabled(context.getSource(), false)));
        balance.then(toggle("gravity",
                "enabled", on -> OverhaulConfig.setFixGravityScaling(on)));
        balance.then(toggle("progression",
                "enabled", on -> OverhaulConfig.setFixProgressionScaling(on)));
        balance.then(toggle("defense",
                "enabled", on -> OverhaulConfig.setFixDefenseScaling(on)));
        balance.then(toggle("tpcost",
                "enabled", on -> OverhaulConfig.setFixTpCostScaling(on)));
        balance.then(Commands.literal("reference")
                .then(Commands.literal("level")
                        .then(RequiredArgumentBuilder
                                .<CommandSourceStack, Integer>argument(
                                        "level",
                                        IntegerArgumentType.integer(1000,
                                                357913941))
                                .executes(context -> {
                                    OverhaulConfig.setBalanceReferenceLevel(
                                            IntegerArgumentType.getInteger(
                                                    context, "level"));
                                    return saveBalance(context.getSource(),
                                            "Balance reference level set.");
                                }))));
        balance.then(Commands.literal("preset")
                .then(Commands.literal("native").executes(
                        context -> setBalancePreset(context.getSource(),
                                false)))
                .then(Commands.literal("extended").executes(
                        context -> setBalancePreset(context.getSource(),
                                true))));
        return balance;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> toggle(
            String literal, String child,
            java.util.function.Consumer<Boolean> setter) {
        return Commands.literal(literal).then(
                Commands.literal(child).then(
                        RequiredArgumentBuilder
                                .<CommandSourceStack, Boolean>argument(
                                        "enabled", BoolArgumentType.bool())
                                .executes(context -> {
                                    setter.accept(BoolArgumentType.getBool(
                                            context, "enabled"));
                                    return balanceStatus(context.getSource());
                                })));
    }

    private static int apply(CommandSourceStack source,
            java.util.function.UnaryOperator<BattlePowerSettings> change) {
        BattlePowerSettings settings =
                change.apply(BattlePowerTp.settings());
        if (!settings.valid()) {
            source.sendFailure(Component.literal(INVALID));
            return 0;
        }
        BattlePowerTp.save(settings);
        BpView.syncAll(source.getServer());
        source.sendSuccess(() -> Component.literal(
                "Battle power TP saved: preset " + settings.preset()
                        + ", source " + settings.source() + ", curve "
                        + settings.curve() + ", stacking "
                        + settings.stacking()), true);
        return status(source);
    }

    private static int status(CommandSourceStack source) {
        BattlePowerSettings settings = BattlePowerTp.settings();
        line(source, "Preset: " + settings.preset() + " | Source: "
                + settings.source() + " | Transformations counted: "
                + (settings.source() == BattlePowerSource.CURRENT_FORM
                ? "YES" : "NO"));
        line(source, "Curve: " + settings.curve() + " | Legacy curve: "
                + (settings.curve() == BattlePowerCurve.LEGACY_LINEAR
                ? "ON" : "OFF"));
        line(source, "Stacking: " + settings.stacking()
                + " | Legacy stacking: "
                + (settings.stacking()
                == BattlePowerStacking.MULTIPLICATIVE ? "ON" : "OFF"));
        line(source, "Low anchor: " + fmt(settings.lowBattlePower())
                + " BP -> x" + fmt(settings.lowMultiplier()));
        line(source, "Mid anchor: " + fmt(settings.midBattlePower())
                + " BP -> x" + fmt(settings.midMultiplier()));
        line(source, "Target: " + fmt(settings.targetBattlePower())
                + " BP -> x" + fmt(settings.targetMultiplier())
                + " | Exponent: "
                + String.format(Locale.ROOT, "%.4f", settings.exponent())
                + " | Cap: " + (settings.cap() == 0.0D ? "UNLIMITED"
                : "x" + fmt(settings.cap())));
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (CommandSyntaxException console) {
            line(source, "Player BP/TP: N/A (console)");
            return 1;
        }
        StatsData statsData = statsOf(player);
        if (statsData == null) {
            line(source, "Player BP/TP: N/A (console)");
            return 1;
        }
        BpSnapshot view = BpView.view(statsData);
        line(source, "Base BP: " + fmt(view.base()) + " | Current BP: "
                + fmt(view.current()) + " | Selected BP: "
                + fmt(view.selected()));
        line(source, "BP TP: x" + fmt(view.multiplier())
                + " | Native DMZ TP: x"
                + fmt(statsData.getTpTotalMultiplier())
                + " | Final TP: x" + fmt(view.settings().combine(
                statsData.getTpTotalMultiplier(), view.multiplier())));
        return 1;
    }

    private static int balanceStatus(CommandSourceStack source) {
        line(source, "Balance fixes: enabled "
                + OverhaulConfig.balanceFixesEnabled()
                + " | Reference level: "
                + OverhaulConfig.balanceReferenceLevel()
                + " | DMZ max stat: " + dmzMaxValue()
                + " | Gravity: " + OverhaulConfig.fixGravityScaling()
                + " | Progression: "
                + OverhaulConfig.fixProgressionScaling()
                + " | Defense: " + OverhaulConfig.fixDefenseScaling()
                + " | TP cost: " + OverhaulConfig.fixTpCostScaling());
        line(source, "Mods present: dragonminez ("
                + modVersion("dragonminez") + "); dmzultra: "
                + (modLoaded("dmzultra") ? modVersion("dmzultra")
                : "absent") + "; noeabosses: "
                + (modLoaded("noeabosses") ? modVersion("noeabosses")
                : "absent") + "; dmzrevamp: "
                + (modLoaded("dmzrevamp") ? modVersion("dmzrevamp")
                : "absent"));
        return 1;
    }

    private static int setBalanceEnabled(CommandSourceStack source,
            boolean enabled) {
        OverhaulConfig.setBalanceFixesEnabled(enabled);
        return saveBalance(source, enabled
                ? "Balance fixes enabled."
                : "Balance fixes disabled.");
    }

    private static int setBalancePreset(CommandSourceStack source,
            boolean extended) {
        OverhaulConfig.setBalanceFixes(extended, extended, extended,
                extended, extended);
        return saveBalance(source, extended
                ? "Balance preset extended: all fixes on."
                : "Balance preset native: all fixes off.");
    }

    private static int saveBalance(CommandSourceStack source,
            String message) {
        OverhaulConfig.saveBalanceSpec();
        BpView.syncAll(source.getServer());
        source.sendSuccess(() -> Component.literal(message
                + " Balance saved and synchronized."), true);
        return balanceStatus(source);
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void line(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }

    private static StatsData statsOf(ServerPlayer player) {
        return StatsProvider.get(StatsCapability.INSTANCE, player)
                .resolve()
                .orElse(null);
    }

    private static boolean modLoaded(String modId) {
        var modList = net.minecraftforge.fml.ModList.get();
        return modList != null && modList.isLoaded(modId);
    }

    private static String modVersion(String modId) {
        var modList = net.minecraftforge.fml.ModList.get();
        if (modList == null) {
            return "absent";
        }
        var container = modList.getModContainerById(modId);
        return container.isEmpty() ? "absent"
                : String.valueOf(container.get().getModInfo().getVersion());
    }

    private static int dmzMaxValue() {
        try {
            return com.dragonminez.common.config.ConfigManager
                    .getServerConfig().getGameplay().getMaxValue();
        } catch (RuntimeException unavailable) {
            return 0;
        }
    }
}
//?}
