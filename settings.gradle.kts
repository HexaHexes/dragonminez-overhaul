pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.minecraftforge.net")
        maven("https://maven.neoforged.net/releases")
        // Loom (the fabric toolchain) publishes its plugin markers here.
        maven("https://maven.fabricmc.net/")
    }
}

plugins {
    // Toolchain provisioning: the compile/test toolchain (Java 21) may not be
    // installed on a runner whose setup-java now provides Java 25 (the daemon
    // JVM from gradle/gradle-daemon-jvm.properties) - foojay downloads the
    // toolchain on demand instead of failing. Inert when it is already present.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    // 0.10.x requires a Java 25 Gradle daemon (gradle/gradle-daemon-jvm.properties
    // provisions it through foojay on every machine and runner) and Gradle 9.7+ -
    // this tree is on Gradle 9.9.3. The compile toolchain is unaffected: the
    // daemon JVM runs the build, the toolchain still emits 1.20.1-era bytecode.
    id("dev.kikugie.stonecutter") version "0.10.2"
}

stonecutter {
    create(rootProject) {
        // One node per loader x Minecraft version; the node name is
        // "<mc>-<loader>" and the version used by version predicates is the
        // Minecraft version alone. Each node builds through its own
        // loader-native script (the split-buildscript shape): ModDevGradle
        // LegacyForge for forge <= 1.20.1. This tree carries a single node -
        // DragonMineZ ships Forge 1.20.1 only, so the fabric/neoforge nodes
        // were removed (issue #54). New targets: add a
        // versions/<node>/gradle.properties, a node line here, and (for a new
        // loader) a build.<loader>.gradle.
        version("1.20.1-forge", "1.20.1").buildscript = "build.forge.gradle"
        vcsVersion = "1.20.1-forge"
    }
}

// Keep in sync with mod_id in gradle.properties. The per-target jar name is
// <mod_id>-<loader>-<mc_version>-<version> (built in the node build scripts);
// rootProject.name stays the plain mod id.
rootProject.name = "dragonminez_overhaul"
