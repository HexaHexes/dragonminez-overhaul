# Repo rules - dragonminez-overhaul

Repo-specific rules and notes. The org-wide `AGENTS.md` beside this file is
maintored in [`neoforge-mod-template`](https://github.com/HexaHexes/neoforge-mod-template)
and pulled in verbatim - **never hand-edit it.** Everything in this file is this
repo's own and is edited freely; keep it aligned with the org rules rather than
restating them.

**Repo:** `HexaHexes/dragonminez-overhaul` - **Mod ID:** `dragonminez_overhaul` - **Branch:** `main` (the one-tree rule)
**Platform:** single-node Stonecutter tree - `1.20.1-forge` (the pack line, Forge 47.4.18); DragonMineZ ships Forge 1.20.1 only, so the fabric and neoforge nodes were removed (issue #54, owner directive) - **Jar:** `versions/1.20.1-forge/build/libs/dragonminez_overhaul-<loader_id>-<minecraft_version>-<version>.jar`

Fork of [lirou-coder/DragonMineZ-Overhaul](https://github.com/lirou-coder/DragonMineZ-Overhaul)
(GPL-3.0): the family keeps the Overhaul systems that interest us, absorbs
them into this repo, and **replaces any feature that overlaps DMZ Sparking**
(never run both - our kept piece wins; see issue #1's triage table). The
stat surface (SPD movement, decimal pipeline, strike-into-melee) lives here
and is consumed by `dragonminez-cultivation`, which depends on this repo -
**layering is one-way: this repo never knows about realms.**

**License (fork-derived):** **GPL-3.0**, not the template's LGPL - `LICENSE`
is the GPL text and `NOTICE` carries the fork attribution (GPLv3 section 2b
requires changes be distributed under the same license). Imported Overhaul
code keeps its provenance; update `NOTICE`/`CREDITS` with every import.

**Dependencies**
- Required: Minecraft, Forge (pack line; same four-node tree as the family). DragonMine Z is the target mod: `modCompileOnly "maven.modrinth:dragonminez"` pinned to Modrinth version id `GTkzwpju` (1.20.1-2.2.1 - same pin as `dragonminez-lore`, `dragonminez-cultivation`, `dragonminez-lightmans`; change them together), plus `modRuntimeOnly` staging of DMZ and its three mandatory dependencies (geckolib `l8N3pwg6`, curios `IPQlZkz1`, terrablender `IfcgopfA`) for the GameTest run.
- `dragonminez-cultivation` depends on **this** repo - never the reverse.

**Test:** `./gradlew runGameTestServer` - `SmokeGameTests` (2 tests on the forge node: mod loads + resource-precision mixin proof; 1 on neoforge; active node `1.20.1-forge`). `expectedTests = 2` in `build.forge.gradle` must match the forge variant's `@GameTest` count.

**Gotchas**
- **The active node is `1.20.1-forge`** (`.sc_active_version`) - DMZ exists only for forge 1.20.1. After changing versioned comments or the active version, run `gradlew "Set active project to 1.20.1-forge"` (the chisel) before building; the committed tree stays chiseled to the active node.
- **Mixin wiring is live** (config `src/main/templates/forge/dragonminez_overhaul.mixins.json` with refmap key, `mixin {}` + annotation processor + `MixinConfigs` manifest in `build.forge.gradle`). An empty mixin config leaves `reobfJar` without its refmap sidecar - wiring and first mixin land together. **Mod-class `@Overwrite` needs `remap = false`** (no obfuscation mapping exists for our targets' methods - the AP rejects a plain `@Overwrite`). Client-array mixins load nowhere in CI; `runClient` before a release - full rules in `docs/mixin-rules.md`.
- **Sparking overlap rule**: wherever a kept Overhaul feature overlaps DMZ Sparking (prestige UI, stats frame, Fusion Reborn, training - see issue #1), the Overhaul piece replaces it - wire the replacement explicitly (config switch or seam), never let both run.
- Four-node tree; CI's `./gradlew build` compiles all four nodes; loader-specific sources carry stonecutter predicates (`//? if forge { ... //?}`), loader-neutral code stays unconditional.
- **Plan lives in issues**: #1 (fork triage, GPL compliance, Sparking replacement). Issues before work; squash-PR to `main`; workflows are template-verbatim.
