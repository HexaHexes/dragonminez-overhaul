//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Source scan over the route logic (issue #30): the graph must derive
 * every dimension from DragonMine Z's destination data, so no route file
 * may carry a dimension literal of its own. The second test keeps the
 * scan honest - a scan that cannot fail would pass vacuously.
 */
class RouteLogicSourceScanTest {

    /** The files that make up the route logic. */
    private static final String[] ROUTE_FILES = {
        "RouteGuide.java", "UnlockRanks.java", "QuestProgression.java",
        "RoutePlanner.java", "QuestRouteService.java"};

    /** A quoted resource identifier, the shape every dimension id has. */
    private static final Pattern RESOURCE_ID =
            Pattern.compile("\"[a-z0-9_.-]+:[a-z0-9_/.-]+\"");

    private static Path repoRoot() {
        Path current = Path.of("").toAbsolutePath();
        for (int up = 0; up < 12 && current != null; up++) {
            if (Files.exists(current.resolve("src").resolve("main").resolve("java")
                    .resolve("org").resolve("bitwisemadness")
                    .resolve("dragonminezoverhaul").resolve("quest")
                    .resolve("RouteGuide.java"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "repository root not found from " + Path.of("").toAbsolutePath());
    }

    @Test
    void theRouteLogicCarriesNoDimensionLiterals() throws IOException {
        Path quest = RouteLogicSourceScanTest.repoRoot().resolve("src")
                .resolve("main").resolve("java").resolve("org")
                .resolve("bitwisemadness").resolve("dragonminezoverhaul")
                .resolve("quest");
        for (String file : RouteLogicSourceScanTest.ROUTE_FILES) {
            String source = Files.readString(quest.resolve(file));
            Matcher matcher = RouteLogicSourceScanTest.RESOURCE_ID.matcher(source);
            if (matcher.find()) {
                fail(file + " must derive every dimension from data, found literal "
                        + matcher.group());
            }
        }
    }

    @Test
    void theScanWouldCatchADimensionLiteral() {
        Matcher matcher = RouteLogicSourceScanTest.RESOURCE_ID
                .matcher("\"minecraft:overworld\"");
        assertTrue(matcher.find(),
                "the scan must be able to fail on a real dimension literal");
    }
}
//?}
