// The Stonecutter project controller (runs once, singleton). The active
// version decides the state of the versioned comments in the shared src/ -
// file-based so the IDE and ad-hoc builds can switch without editing this
// file. CI builds each node's generated sources explicitly.
plugins {
    id("dev.kikugie.stonecutter")
    // Pre-register the loader toolkit on the build classpath (apply false) so
    // the node script can apply it by id without a version.
    id("net.neoforged.moddev.legacyforge") version "2.0.148" apply false
}

stonecutter active file(".sc_active_version")

stonecutter parameters {
    // Boolean constant from the node's loader suffix: versions/<node> names
    // end in -forge, and the versioned comments in src/ branch on it (e.g.
    // //? if forge { ... //?}). The neoforge/fabric constants went with the
    // removed nodes (issue #54). Feature-parity gates use version predicates
    // instead (//? if 1.21.1): an integration exists per Minecraft version
    // across loaders, not per loader.
    constants.match(current.project.substringAfterLast('-'), "forge")
}
