//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Pins the compat layer's gate (charter issue #36 step 4, issue #40):
 * the compat config carries the plugin and targets Better Dragon Balls
 * classes only, the main config stays unconditional, and the plugin's
 * decision differs exactly with BDB on versus off the classpath. The
 * suite's own classpath never carries BDB, so the real probe's answer
 * here is the BDB-absent branch every CI boot takes - the boot-log
 * byte-quiet grep in the node's build script proves the other half.
 */
class BdbCompatPluginTest {

    /** The compat set's mixin entries, relative to the config's package. */
    private static final List<String> COMPAT_MIXINS = List.of(
            "bdb.WishMenuNoticeMixin");

    private static Path repoRoot() {
        Path current = Path.of("").toAbsolutePath();
        for (int up = 0; up < 12 && current != null; up++) {
            if (Files.exists(current.resolve("src").resolve("main").resolve("java")
                    .resolve("org").resolve("bitwisemadness")
                    .resolve("dragonminezoverhaul"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "repository root not found from " + Path.of("").toAbsolutePath());
    }

    private static Path template(String name) {
        return BdbCompatPluginTest.repoRoot().resolve("src").resolve("main")
                .resolve("templates").resolve("forge").resolve(name);
    }

    private static JsonObject config(String name) throws IOException {
        return JsonParser.parseString(Files.readString(BdbCompatPluginTest
                .template(name))).getAsJsonObject();
    }

    @Test
    void theCompatConfigPinsThePluginAndOnlyBdbTargets() throws IOException {
        JsonObject compat = BdbCompatPluginTest.config(
                "dragonminez_overhaul.compat.mixins.json");
        assertEquals("org.bitwisemadness.dragonminezoverhaul.mixin.compat"
                + ".BdbCompatPlugin", compat.get("plugin").getAsString(),
                "the compat set must be gated by the presence plugin");
        assertEquals("dragonminez_overhaul.mixins.refmap.json",
                compat.get("refmap").getAsString(),
                "the compat set shares the one refmap");
        assertTrue(compat.get("required").getAsBoolean(),
                "a bad compat apply must fail the boot, not pass silently");
        List<String> listed = new ArrayList<>();
        compat.getAsJsonArray("mixins").forEach(entry ->
                listed.add(entry.getAsString()));
        assertEquals(BdbCompatPluginTest.COMPAT_MIXINS, listed,
                "the compat config lists exactly the reviewed set");
    }

    @Test
    void theMainConfigStaysUnconditional() throws IOException {
        JsonObject main = BdbCompatPluginTest.config(
                "dragonminez_overhaul.mixins.json");
        assertNull(main.get("plugin"),
                "the main set applies everywhere and must carry no gate");
        assertFalse(main.toString().contains("de.batuhan"),
                "no main-config entry may reference Better Dragon Balls");
    }

    @Test
    void theCompatConfigCarriesNoStrayMixin() throws IOException {
        JsonObject compat = BdbCompatPluginTest.config(
                "dragonminez_overhaul.compat.mixins.json");
        assertEquals(BdbCompatPluginTest.COMPAT_MIXINS.size(),
                compat.getAsJsonArray("mixins").size(),
                "every compat mixin is a reviewed BDB integration - the"
                        + " config lists exactly the reviewed set");
    }

    @Test
    void theGateOpensAndClosesTheWholeSet() {
        BdbCompatPlugin open = new BdbCompatPlugin(name -> true);
        for (String entry : BdbCompatPluginTest.COMPAT_MIXINS) {
            assertTrue(open.shouldApplyMixin(
                    "de.batuhan.dmzbetterballs.custom.WishMenuBinding", entry),
                    "with BDB present the set applies: " + entry);
        }
        BdbCompatPlugin closed = new BdbCompatPlugin(name -> false);
        for (String entry : BdbCompatPluginTest.COMPAT_MIXINS) {
            assertFalse(closed.shouldApplyMixin(
                    "de.batuhan.dmzbetterballs.custom.WishMenuBinding", entry),
                    "without BDB the set is skipped silently: " + entry);
        }
    }

    @Test
    void theProbeAnswersThisClasspath() {
        assertFalse(BdbCompatPlugin.onClasspath(BdbCompatPlugin.PROBE_CLASS),
                "the suite's classpath has no Better Dragon Balls - this is"
                        + " the branch every CI boot takes");
        assertTrue(BdbCompatPlugin.onClasspath("java.lang.String"),
                "the probe must find classes that are present");
        assertFalse(BdbCompatPlugin.onClasspath("org.example.Missing"),
                "a missing class reads as absent, never as a failure");
        BdbCompatPlugin production = new BdbCompatPlugin();
        assertFalse(production.shouldApplyMixin(
                "de.batuhan.dmzbetterballs.custom.WishMenuBinding",
                "bdb.WishMenuNoticeMixin"),
                "the production plugin must close the set on this classpath");
    }

    @Test
    void thePluginStaysInertOutsideTheDecision() {
        BdbCompatPlugin plugin = new BdbCompatPlugin(name -> false);
        plugin.onLoad("org.bitwisemadness.dragonminezoverhaul.mixin.compat");
        assertNull(plugin.getMixins(),
                "the config's own mixin list is the set - the plugin adds none");
        assertNull(plugin.getRefMapperConfig(),
                "the refmap rides the config, not the plugin");
        plugin.acceptTargets(java.util.Set.of(), java.util.Set.of());
        plugin.preApply("de.batuhan.dmzbetterballs.custom.WishMenuBinding",
                null, "bdb.WishMenuNoticeMixin", null);
        assertNotNull(plugin, "a no-op plugin must not throw");
    }
}
//?}
