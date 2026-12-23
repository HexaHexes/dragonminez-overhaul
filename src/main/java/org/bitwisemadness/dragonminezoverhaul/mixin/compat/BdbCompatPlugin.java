//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.compat;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Gates the {@code dragonminez_overhaul.compat.mixins.json} set on Better
 * Dragon Balls being on the classpath (charter issue #36 step 4, issue
 * #40): every mixin in that config targets a BDB class, so when the mod
 * is absent - the pack's server and client today - the whole set is
 * skipped and the boot stays byte-quiet. Nothing here logs during
 * {@code onLoad} or {@code shouldApplyMixin}; the only output is the
 * {@code postApply} line that proves the applied set in a boot log, and
 * the one warning for a BDB install this layer can no longer see into.
 *
 * <p>The probe is the class file the compat mixins target, answered by a
 * resource lookup on this plugin's own loader - a presence check that
 * never defines the class (a defined mixin target dies with
 * {@code MixinTargetAlreadyLoadedException}). When BDB ships but no
 * longer carries that class, the layer stays off and a single warning
 * says so - the mixin-rules rule that a compat layer must never fail a
 * boot or disappear without a trace.</p>
 */
public final class BdbCompatPlugin implements IMixinConfigPlugin {

    /** The BDB class the compat set targets; the presence probe. */
    public static final String PROBE_CLASS =
            "de.batuhan.dmzbetterballs.custom.WishMenuBinding";

    /** BDB's mod id, for the installed-but-unreadable warning only. */
    private static final String BDB_MOD_ID = "dmzbetterdragonballs";

    private static final Logger LOG = LoggerFactory.getLogger("dragonminez_overhaul");

    private final Predicate<String> present;

    private boolean warned;

    /** The production plugin: probes the real classpath. */
    public BdbCompatPlugin() {
        this(BdbCompatPlugin::onClasspath);
    }

    /**
     * Overload for the suite, which pins both gate branches without BDB
     * on any classpath.
     *
     * @param present the presence probe to consult
     */
    BdbCompatPlugin(Predicate<String> present) {
        this.present = present;
    }

    /**
     * The real probe: does this plugin's loader carry the target class
     * file - a resource lookup, never a class load. {@link Class#forName}
     * in any mode **defines** the class, and a mixin target that is already
     * defined when Mixin reaches it dies with
     * {@code MixinTargetAlreadyLoadedException} ("loaded too early") - paid
     * for on the gate. The resource answer is the same class-presence
     * question with none of the poison.
     *
     * @param name the binary class name to look for
     * @return whether the class file is on this loader's graph
     */
    static boolean onClasspath(String name) {
        String resource = name.replace('.', '/') + ".class";
        return BdbCompatPlugin.class.getClassLoader()
                .getResource(resource) != null;
    }

    /**
     * Whether Forge's loading mod list has discovered BDB - the second
     * half of the warning's condition, kept out of the probe so the
     * probe itself stays a pure classpath question.
     *
     * @return true only when the loading mod list names BDB's mod id
     */
    private static boolean bdbDiscovered() {
        try {
            return net.minecraftforge.fml.loading.FMLLoader.getLoadingModList()
                    .getModFileById(BDB_MOD_ID) != null;
        } catch (Throwable unavailable) {
            // No loading mod list to consult (very early boot, or a bare
            // classpath such as the unit suite): treat as not discovered.
            return false;
        }
    }

    @Override
    public void onLoad(String mixinPackage) {
    }


    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        boolean apply = this.present.test(PROBE_CLASS);
        if (!apply && !this.warned && bdbDiscovered()) {
            this.warned = true;
            LOG.warn("Better Dragon Balls ({}) is installed but its {} class"
                            + " is unavailable; the {} compat layer stays off",
                    BDB_MOD_ID, PROBE_CLASS, "dragonminez_overhaul");
        }
        return apply;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass,
            String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass,
            String mixinClassName, IMixinInfo mixinInfo) {
        // Runs only where the gate opened - the boot-log line the gate
        // proof greps for (issue #40): the applied compat set differs
        // with BDB present, and is entirely absent without it.
        LOG.info("compat mixin applied: {} -> {}", mixinClassName,
                targetClassName);
    }
}
//?}
