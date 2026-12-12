package org.bitwisemadness.examplemod;

import com.mojang.logging.LogUtils;
//? if neoforge {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
//?} elif forge {
/*import net.minecraftforge.fml.common.Mod;
 *///?} else {
/*import net.fabricmc.api.ModInitializer;
 *///?}
import org.slf4j.Logger;

/**
 * Template mod entry point.
 *
 * <p>The loader differences live in the versioned comments above and below:
 * NeoForge injects the mod event bus into the constructor, Forge takes none,
 * and Fabric uses a {@code ModInitializer} entrypoint declared in
 * {@code fabric.mod.json} (the per-loader templates in
 * {@code src/main/templates/<loader>} carry each loader's metadata file).
 * Rename {@link #MOD_ID} to match {@code mod_id} in {@code gradle.properties}
 * as part of the rename checklist in the README.</p>
 */
//? if neoforge {
@Mod(ExampleMod.MOD_ID)
public final class ExampleMod {
//?} elif forge {
/*@Mod(ExampleMod.MOD_ID)
public final class ExampleMod {
*///?} else {
/*public final class ExampleMod implements ModInitializer {
 *///?}

    public static final String MOD_ID = "examplemod";
    public static final Logger LOGGER = LogUtils.getLogger();

    //? if neoforge {
    public ExampleMod(IEventBus modBus) {
        LOGGER.info("Example Mod initialized");
    }
    //?} elif forge {
    /*public ExampleMod() {
        LOGGER.info("Example Mod initialized");
    }
     *///?} else {
    /*@Override
    public void onInitialize() {
        LOGGER.info("Example Mod initialized");
    }
     *///?}
}
