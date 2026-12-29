//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Source scan over the mod constructor (issue #47 follow-up): the
 * /bptp tree only reaches the game when its register listener sits on
 * the event bus, and the missing subscription shipped once already.
 * The second test keeps the scan honest - a scan that cannot fail
 * would pass vacuously.
 */
class BpCommandsSourceScanTest {

    /** The subscription the mod constructor must carry. */
    private static final String LISTENER =
            "MinecraftForge.EVENT_BUS.addListener(BpCommands::onRegisterCommands)";

    private static Path constructorSource() throws IOException {
        Path current = Path.of("").toAbsolutePath();
        for (int up = 0; up < 12 && current != null; up++) {
            Path candidate = current.resolve("src").resolve("main")
                    .resolve("java").resolve("org").resolve("bitwisemadness")
                    .resolve("dragonminezoverhaul")
                    .resolve("DragonMineZOverhaul.java");
            if (Files.exists(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "repository root not found from " + Path.of("").toAbsolutePath());
    }

    private static boolean registers(String constructorText) {
        return constructorText.contains(BpCommandsSourceScanTest.LISTENER);
    }

    @Test
    void theModConstructorRegistersTheBpCommandTree() throws IOException {
        String source = Files.readString(
                BpCommandsSourceScanTest.constructorSource());
        assertTrue(BpCommandsSourceScanTest.registers(source),
                "the /bptp tree never registers without this subscription");
    }

    @Test
    void theScanWouldCatchAMissingSubscription() {
        assertFalse(BpCommandsSourceScanTest.registers(
                "MinecraftForge.EVENT_BUS.addListener(BpView::tick);"),
                "the scan must be able to fail on a constructor without it");
    }
}
//?}
