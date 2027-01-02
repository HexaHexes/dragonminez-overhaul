package org.bitwisemadness.dragonminezoverhaul;

import com.mojang.logging.LogUtils;
import org.bitwisemadness.dragonminezoverhaul.compat.DmzPrestigeCompat;
//? if neoforge {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
*///?} elif forge {
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.bitwisemadness.dragonminezoverhaul.config.OverhaulConfig;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpCommands;
import org.bitwisemadness.dragonminezoverhaul.battlePowerTp.BpView;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DbCommands;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.DbCooldowns;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.OverworldCooldownData;
import org.bitwisemadness.dragonminezoverhaul.dbcooldowns.WishOwner;
import org.bitwisemadness.dragonminezoverhaul.init.SpeedAttributes;
import org.bitwisemadness.dragonminezoverhaul.network.OverhaulNetwork;
import org.bitwisemadness.dragonminezoverhaul.quest.QuestMarkerEvents;
import org.bitwisemadness.dragonminezoverhaul.speed.SpdCombatScalingEvents;
import org.bitwisemadness.dragonminezoverhaul.speed.SpeedRevampEvents;
 //?} else {
/*import net.fabricmc.api.ModInitializer;
 *///?}
import org.slf4j.Logger;

/**
 * DragonMine Z: Overhaul mod entry point.
 *
 * <p>The loader differences live in the versioned comments above and below:
 * NeoForge injects the mod event bus into the constructor, Forge takes none,
 * and Fabric uses a {@code ModInitializer} entrypoint declared in
 * {@code fabric.mod.json} (the per-loader templates in
 * {@code src/main/templates/<loader>} carry each loader's metadata file).
 * {@link #MOD_ID} must match {@code mod_id} in {@code gradle.properties}.</p>
 */
//? if neoforge {
/*@Mod(DragonMineZOverhaul.MOD_ID)
public final class DragonMineZOverhaul {
*///?} elif forge {
@Mod(DragonMineZOverhaul.MOD_ID)
public final class DragonMineZOverhaul {
//?} else {
/*public final class DragonMineZOverhaul implements ModInitializer {
 *///?}

    public static final String MOD_ID = "dragonminez_overhaul";
    public static final Logger LOGGER = LogUtils.getLogger();

    //? if neoforge {
    /*public DragonMineZOverhaul(IEventBus modBus) {
        LOGGER.info("DragonMine Z: Overhaul initialized");
    }
    *///?} elif forge {
    public DragonMineZOverhaul() {
        OverhaulConfig.register();
        OverhaulNetwork.register();
        SpeedAttributes.register(FMLJavaModLoadingContext.get().getModEventBus());
        // LOWEST: after DragonMineZ's own stat update (default priority).
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,
                SpeedRevampEvents::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(SpdCombatScalingEvents::onKiAttackFire);
        MinecraftForge.EVENT_BUS.addListener(SpdCombatScalingEvents::onStrikeCast);
        MinecraftForge.EVENT_BUS.addListener(SpdCombatScalingEvents::onPlayerDash);
        MinecraftForge.EVENT_BUS.addListener(SpdCombatScalingEvents::reducePendingCooldowns);
        MinecraftForge.EVENT_BUS.addListener(SpeedRevampEvents::onPlayerLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(SpeedRevampEvents::onPlayerRespawn);
        MinecraftForge.EVENT_BUS.addListener(SpeedRevampEvents::onPlayerClone);
        MinecraftForge.EVENT_BUS.addListener(SpeedRevampEvents::onPlayerLoggedIn);
        // The foreign prestige mod's login notice (issue #1 WP5): one
        // line while another mod owns prestige and ours stands down.
        MinecraftForge.EVENT_BUS.addListener(DmzPrestigeCompat::onPlayerLoggedIn);
        // Dragon ball wish cooldowns (charter issue #36): the store seam is
        // the only thing that touches SavedData, so a disabled config never
        // creates the file.
        DbCooldowns dbCooldowns = DbCooldowns.install(new OverworldCooldownData());
        MinecraftForge.EVENT_BUS.addListener(dbCooldowns::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(dbCooldowns::onPlayerLoggedIn);
        MinecraftForge.EVENT_BUS.addListener(dbCooldowns::onPlayerLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(dbCooldowns::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(DbCommands::onRegisterCommands);
        // Wish ownership (charter issue #36 step 2): tags summoned dragons
        // so the wish guard consults the summoning account's timer.
        WishOwner wishOwner = new WishOwner();
        MinecraftForge.EVENT_BUS.addListener(wishOwner::onEntityJoinLevel);
        MinecraftForge.EVENT_BUS.addListener(wishOwner::onEntityInteract);
        // Quest markers (charter issue #28 step 1, issue #29): the server
        // tracks the active quest and syncs its next objective's anchor.
        MinecraftForge.EVENT_BUS.addListener(QuestMarkerEvents::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(QuestMarkerEvents::onDimensionChange);
        MinecraftForge.EVENT_BUS.addListener(QuestMarkerEvents::onPlayerLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(QuestMarkerEvents::onServerStopping);
        // Battle power TP scaling (charter issue #42): the view syncs on
        // login, every tenth tick and after every config change.
        MinecraftForge.EVENT_BUS.addListener(BpView::tick);
        MinecraftForge.EVENT_BUS.addListener(BpCommands::onRegisterCommands);
        LOGGER.info("DragonMine Z: Overhaul initialized");
    }
     //?} else {
    /*@Override
    public void onInitialize() {
        LOGGER.info("DragonMine Z: Overhaul initialized");
    }
     *///?}
}
