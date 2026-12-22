//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.CommandNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;

/**
 * Pins the {@code /dragonball} command tree (charter issue #36 step 3) by
 * parsing it: the root's permission gate, the alias, every documented
 * literal path, the source mod's profile subtree shape, the duration
 * syntax accepted at parse time, and the lang keys the feedback resolves
 * through. Parsing needs no server; execution stays with the gametest
 * boot proof.
 */
class DbCommandsTest {

    /** A source at the given permission level; parsing runs the gate. */
    private static CommandSourceStack source(int permission) {
        return new CommandSourceStack(null, net.minecraft.world.phys.Vec3.ZERO,
                net.minecraft.world.phys.Vec2.ZERO, null,
                permission, "test", null, null, null);
    }

    /** A permissive level-2 source. */
    private static CommandSourceStack source() {
        return DbCommandsTest.source(DbCommands.PERMISSION_LEVEL);
    }

    private static CommandDispatcher<CommandSourceStack> dispatcher() {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        DbCommands.register(dispatcher);
        return dispatcher;
    }

    private static void assertParses(String line) {
        ParseResults<CommandSourceStack> results =
                DbCommandsTest.dispatcher().parse(line, DbCommandsTest.source());
        assertTrue(results.getReader().getRemaining().isEmpty(),
                "the whole line must parse: " + line);
    }

    private static void assertFails(String line) {
        ParseResults<CommandSourceStack> results =
                DbCommandsTest.dispatcher().parse(line, DbCommandsTest.source());
        assertTrue(results.getExceptions().size() > 0
                        || !results.getReader().getRemaining().isEmpty(),
                "the line must not fully parse: " + line);
    }

    @Test
    void theRootRequiresTheSourceModsPermissionLevel() {
        assertEquals(2, DbCommands.PERMISSION_LEVEL,
                "the source bytecode gates the root at permission level 2");
        CommandNode<CommandSourceStack> alias =
                DbCommandsTest.dispatcher().getRoot().getChild(DbCommands.ALIAS);
        assertNotNull(alias, "the alias node must register");
        assertTrue(alias.getRequirement() != null,
                "the alias carries the permission requirement");
        assertTrue(alias.getRedirect() != null,
                "the alias redirects into the dragonball tree");
        assertTrue(alias.getRedirect().getRequirement() != null,
                "the redirected root carries the permission requirement");
    }

    @Test
    void everyPathIsRefusedBelowTheRootGate() {
        for (String line : List.of("dragonball modes",
                "dragonball cooldown get earth", "dragonball scope shared",
                "dbcooldown duration get earth")) {
            ParseResults<CommandSourceStack> results = DbCommandsTest
                    .dispatcher().parse(line, DbCommandsTest.source(1));
            assertTrue(results.getExceptions().size() > 0
                            || !results.getReader().getRemaining().isEmpty(),
                    "a level-1 source must not parse: " + line);
        }
    }

    @Test
    void everyDocumentedLiteralPathParses() {
        DbCommandsTest.assertParses("dragonball");
        DbCommandsTest.assertParses("dragonball cooldown get");
        DbCommandsTest.assertParses("dragonball cooldown get earth");
        DbCommandsTest.assertParses("dragonball cooldown get earth Steve");
        DbCommandsTest.assertParses("dragonball cooldown reset earth");
        DbCommandsTest.assertParses("dragonball cooldown reset earth confirm");
        DbCommandsTest.assertParses("dragonball cooldown reset earth Steve");
        DbCommandsTest.assertParses("dragonball cooldown reset earth Steve confirm");
        DbCommandsTest.assertParses("dragonball cooldown reset all");
        DbCommandsTest.assertParses("dragonball cooldown reset all confirm");
        DbCommandsTest.assertParses("dragonball cooldown set earth 12h");
        DbCommandsTest.assertParses("dragonball cooldown set earth 12h Steve");
        DbCommandsTest.assertParses("dragonball duration get namek");
        DbCommandsTest.assertParses("dragonball duration set namek 48h");
        DbCommandsTest.assertParses("dragonball scope");
        DbCommandsTest.assertParses("dragonball scope personal");
        DbCommandsTest.assertParses("dragonball scope shared");
        DbCommandsTest.assertParses("dragonball timemode");
        DbCommandsTest.assertParses("dragonball timemode realtime");
        DbCommandsTest.assertParses("dragonball timemode playtime");
        DbCommandsTest.assertParses("dragonball modes");
    }

    @Test
    void theProfileSubtreeMatchesTheSourceShape() {
        DbCommandsTest.assertParses("dragonball profile Steve");
        DbCommandsTest.assertParses("dragonball profile Steve clear earth account");
        DbCommandsTest.assertParses(
                "dragonball profile Steve clear earth account confirm");
        DbCommandsTest.assertParses(
                "dragonball profile Steve assign earth account confirm");
        DbCommandsTest.assertParses("dragonball profile Steve clear-all");
        DbCommandsTest.assertParses(
                "dragonball profile Steve clear-all confirm");

        CommandNode<CommandSourceStack> profile =
                DbCommandsTest.dispatcher().getRoot().getChild("dragonball")
                        .getChild("profile");
        assertNotNull(profile, "the profile node must register");
        CommandNode<CommandSourceStack> player = profile.getChild("player");
        assertNotNull(player, "profile targets a player argument");
        CommandNode<CommandSourceStack> clear = player.getChild("clear");
        assertNotNull(clear, "the clear branch must register");
        CommandNode<CommandSourceStack> assign = player.getChild("assign");
        assertNotNull(assign, "the assign branch must register");
        for (BallSet set : BallSet.values()) {
            CommandNode<CommandSourceStack> identity =
                    clear.getChild(set.key).getChild("identity");
            assertNotNull(identity,
                    "clear " + set.key + " takes the identity word");
            assertNotNull(identity.getChild("confirm"),
                    "clear " + set.key + " asks for the confirm step");
            assertNotNull(assign.getChild(set.key).getChild("identity")
                            .getChild("confirm"),
                    "assign " + set.key + " asks for the confirm step");
        }
        CommandNode<CommandSourceStack> clearAll = player.getChild("clear-all");
        assertNotNull(clearAll, "the clear-all branch must register");
        assertNotNull(clearAll.getChild("confirm"),
                "clear-all asks for the confirm step");
        assertTrue(clearAll.getRedirect() == null,
                "clear-all executes in place, it does not redirect");
    }

    @Test
    void theDurationSyntaxIsParsedAndGarbageIsRejected() {
        DbCommandsTest.assertParses("dragonball duration set super 12h");
        DbCommandsTest.assertFails("dragonball duration bogus");
        DbCommandsTest.assertFails("dragonball duration set super 12h Steve");
        assertThrows(IllegalArgumentException.class,
                () -> DurationParser.parse("5x"),
                "the parser rejects unknown units");
        assertThrows(IllegalArgumentException.class,
                () -> DurationParser.parse("-5m"),
                "the parser rejects negative times");
        assertEquals(DurationParser.parse("12h"),
                DurationParser.parse("12H"),
                "duration parsing is case-insensitive");
    }

    @Test
    void theFeedbackResolvesThroughLangKeys() throws IOException {
        Path root = DbCommandsTest.repoRoot();
        Path lang = root.resolve("src").resolve("main").resolve("resources")
                .resolve("assets").resolve("dragonminez_overhaul").resolve("lang")
                .resolve("en_us.json");
        String json = Files.readString(lang);
        for (String key : List.of("free", "remaining", "reset", "reset_all",
                "set", "duration_default", "duration_pinned", "duration_set",
                "modes", "nochange", "identity", "inspect", "no_provider",
                "profile_cleared_set", "profile_cleared_all", "confirm",
                "personal_console", "super_provider", "invalid_duration",
                "set.earth", "set.namek", "set.super")) {
            assertTrue(json.contains("\"commands.dragonminez_overhaul"
                    + ".dbcooldowns." + key + "\""),
                    "lang key must exist: " + key);
        }
        assertTrue(!json.contains("dbcooldowns.mode_set"),
                "the retired mode_set key must stay removed");
    }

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
}
//?}
