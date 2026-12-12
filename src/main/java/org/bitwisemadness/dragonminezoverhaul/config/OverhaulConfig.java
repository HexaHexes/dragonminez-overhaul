//? if forge {
package org.bitwisemadness.dragonminezoverhaul.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/**
 * Server configuration for DragonMine Z: Overhaul.
 *
 * <p>Forge-only while M1 targets the pack's loader node: the config-spec
 * class differs per loader and every node that ships features registers its
 * own. Registered from the mod constructor; reads before the config loads
 * fall back to the stock-compatible default, so early calls behave exactly
 * like DragonMineZ does today.</p>
 */
public final class OverhaulConfig {

    /** Stock-compatible rounding step: DMZ rounds resources to quarters. */
    public static final double STOCK_STORAGE_STEP = 0.25D;

    /** Server config file name ({@code config/dragonminez_overhaul-server.toml}). */
    public static final String FILE_NAME = "dragonminez_overhaul-server.toml";

    /** The server spec; registered via {@link #register()}. */
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.DoubleValue RESOURCE_STORAGE_STEP;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("Resource storage precision").push("resources");
        RESOURCE_STORAGE_STEP = builder
                .comment("Rounding step for ki, stamina and poise storage, in resource units.",
                        "0 disables rounding (raw float storage); 0.25 matches DragonMineZ stock",
                        "quarter-unit behaviour. See the stat rework (overhaul issue #1).")
                .defineInRange("resourceStorageStep", STOCK_STORAGE_STEP, 0.0D, 1.0D);
        builder.pop();
        SPEC = builder.build();
    }

    private OverhaulConfig() {
    }

    /** Registers the server config; called from the mod constructor. */
    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SPEC, FILE_NAME);
    }

    /**
     * The configured resource rounding step.
     *
     * @return the step, or {@link #STOCK_STORAGE_STEP} while the config is
     *     not loaded yet (keeps login-time reads stock-compatible)
     */
    public static double storageStep() {
        if (!SPEC.isLoaded()) {
            return STOCK_STORAGE_STEP;
        }
        return RESOURCE_STORAGE_STEP.get();
    }
}
//?}
