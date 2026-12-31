//? if forge {
package org.bitwisemadness.dragonminezoverhaul.prestige;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The prestige wiring, pinned by source scan (issue #1 WP5): the award
 * fold rides the existing battle-power hooks in statement order - no
 * second injector to order against - the stats-screen redirect targets
 * the call DragonMineZ 2.2.1 actually makes (the 2026-12-30 crash), the
 * TP mixin keeps its hands off the source layer (the owner's
 * double-count ruling), and both jsons register the new mixins.
 *
 * <p>The normalization strips whitespace, quotes and {@code +} so a
 * needle survives both line breaks and spotless's string-concatenation
 * wrapping; every needle passes through the same transform as the
 * source, so a match can never be an artifact of either.</p>
 */
class PrestigeCompositionScanTest {

    private static Path repoRoot() {
        Path current = Path.of("").toAbsolutePath();
        for (int up = 0; up < 12 && current != null; up++) {
            if (Files.exists(current.resolve("src").resolve("main")
                    .resolve("java").resolve("org").resolve("bitwisemadness")
                    .resolve("dragonminezoverhaul").resolve("mixin")
                    .resolve("TpGainScalingMixin.java"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "repository root not found from " + Path.of("").toAbsolutePath());
    }

    private static String read(String... parts) throws IOException {
        Path path = PrestigeCompositionScanTest.repoRoot();
        for (String part : parts) {
            path = path.resolve(part);
        }
        return Files.readString(path);
    }

    /** Whitespace, quotes and concatenation signs, stripped. */
    private static String flat(String source) {
        return source.replaceAll("[\\s\"+]+", "");
    }

    /** Pins a normalized needle in a normalized source. */
    private static void pins(String source, String needle,
            String message) {
        assertTrue(PrestigeCompositionScanTest.flat(source)
                .contains(PrestigeCompositionScanTest.flat(needle)),
                message);
    }

    /** Excludes a normalized needle from a normalized source. */
    private static void excludes(String source, String needle,
            String message) {
        assertFalse(PrestigeCompositionScanTest.flat(source)
                .contains(PrestigeCompositionScanTest.flat(needle)),
                message);
    }

    @Test
    void theAwardFoldRidesTheBattlePowerHooksInOrder() throws IOException {
        String source = PrestigeCompositionScanTest.read("src", "main",
                "java", "org", "bitwisemadness", "dragonminezoverhaul",
                "mixin", "TpGainScalingMixin.java");
        PrestigeCompositionScanTest.pins(source,
                "PrestigeSystem.foldAward(TpAwardScaling.scale(",
                "prestige must fold the battle-power result, not the "
                        + "other way around");
        PrestigeCompositionScanTest.pins(source,
                "method=\"calculateTPGain(ILcom/dragonminez/common/config/"
                        + "TpSource;)I\"",
                "the story funnel hook stays");
        PrestigeCompositionScanTest.pins(source,
                "@At(value = \"RETURN\", ordinal = 1)",
                "the event funnel ordinal pin stays");
        PrestigeCompositionScanTest.excludes(source, "@Redirect",
                "the funnel hooks stay injects (two redirects on one "
                        + "call site collide with cultivation)");
    }

    @Test
    void theStatsScreenTargetsTheCallDragonMineZMakes() throws IOException {
        String source = PrestigeCompositionScanTest.read("src", "main",
                "java", "org", "bitwisemadness", "dragonminezoverhaul",
                "mixin", "client", "StatsScreenFactorMixin.java");
        PrestigeCompositionScanTest.pins(source,
                "getTpSourceMultiplier(Lcom/dragonminez/common/config/"
                        + "TpSource;)D",
                "the redirect must target the row's real call");
        PrestigeCompositionScanTest.pins(source,
                "overhaul$combinedTotal(StatsData",
                "the handler is receiver + original args, the "
                        + "@Redirect rule (receiver first)");
        PrestigeCompositionScanTest.pins(source,
                "TpSource source)",
                "the handler is receiver + original args, the "
                        + "@Redirect rule (original arg second)");
        PrestigeCompositionScanTest.pins(source,
                "PrestigeSystem.tpMultiplier(statsData)",
                "the row folds prestige outermost");
        PrestigeCompositionScanTest.excludes(source,
                "getTpTotalMultiplier()D",
                "the dead target that crashed the 2026-12-30 client "
                        + "must not come back");
    }

    @Test
    void theTpMixinStaysOutOfTheSourceLayer() throws IOException {
        String source = PrestigeCompositionScanTest.read("src", "main",
                "java", "org", "bitwisemadness", "dragonminezoverhaul",
                "mixin", "StatsDataPrestigeTpMixin.java");
        PrestigeCompositionScanTest.pins(source,
                "method = \"getTpAdditiveMultiplier\"",
                "the display keeps the additive inject");
        PrestigeCompositionScanTest.excludes(source,
                "method = \"getTpSourceMultiplier\"",
                "the source layer belongs to A40.1 and the award fold; "
                        + "a second scaling there double-counts");
        PrestigeCompositionScanTest.excludes(source,
                "method = \"getTpTotalMultiplier\"",
                "the display inject lives on the additive total");
    }

    @Test
    void theSparkingSeamCarriesBothReadsAsStaticHandlers()
            throws IOException {
        String source = PrestigeCompositionScanTest.read("src", "main",
                "java", "org", "bitwisemadness", "dragonminezoverhaul",
                "mixin", "compat", "sparking",
                "OverhaulStatsPrestigeSeamMixin.java");
        PrestigeCompositionScanTest.pins(source,
                "method = \"prestigeEnabled()Z\"",
                "the master switch seam");
        PrestigeCompositionScanTest.pins(source,
                "method = \"prestigeTp(Lcom/dragonminez/common/stats/"
                        + "StatsData;)D\"",
                "the TP line seam");
        PrestigeCompositionScanTest.pins(source,
                "private static void overhaul$",
                "static targets need static handlers");
        PrestigeCompositionScanTest.pins(source,
                "PrestigeSystem.enabled()",
                "the switch reads our gate");
        PrestigeCompositionScanTest.pins(source, "@Pseudo",
                "the seam must survive Sparking's absence");
    }

    @Test
    void theJsonsRegisterTheNewMixins() throws IOException {
        String main = PrestigeCompositionScanTest.read("src", "main",
                "templates", "forge", "dragonminez_overhaul.mixins.json");
        PrestigeCompositionScanTest.pins(main,
                "\"StatsDataPrestigeDataMixin\"",
                "the persistence mixin is registered");
        PrestigeCompositionScanTest.pins(main,
                "\"StatsDataPrestigeTpMixin\"",
                "the display mixin is registered");
        String compat = PrestigeCompositionScanTest.read("src", "main",
                "templates", "forge",
                "dragonminez_overhaul.compat.mixins.json");
        PrestigeCompositionScanTest.pins(compat,
                "\"sparking.OverhaulStatsPrestigeSeamMixin\"",
                "the Sparking seam is registered in the routed set");
    }
}
//?}
