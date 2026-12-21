# DragonMine Z: Overhaul

The Dragon Mine Z gameplay overhaul, kept alive by the DragonMine Z addon
family - a fork of
[lirou-coder/DragonMineZ-Overhaul](https://github.com/lirou-coder/DragonMineZ-Overhaul)
that absorbs the full mod, keeps the systems that interest us, and extends
them where our other addons need a foundation.

## What it does

- **The stat surface**: the SKP -> **SPD** rework (movement ramp with caps,
  attack/swim/flight speed, dash and skill cooldowns, ki cast speed),
  **decimal precision** for resources and stats, and **strike attacks
  dealing melee damage** with STR as the sole physical-damage stat.
  Form-key fate (issue #27, owner-ruled): movement speed scales only
  from `speedMultiplier` (the `SPEED` form key, DMZ's speed system) and
  the raw SKP stat the ramp reads - `skpMultiplier` (the `SKP` form key)
  is **not** a speed knob and is ignored for speed tuning.
- **The kept Overhaul systems** - triaged feature by feature from the
  original (movement and Dynamic Growth first, then class/race identities,
  strike clashes, technique tiers, fusion, prestige and the rest; the
  keep/drop table lives in this repo's issue #1).
- **Replaces overlapping features**: where a kept piece overlaps DMZ
  Sparking (prestige UI, stats frame, Fusion Reborn, training), this mod's
  version takes over - never both at once.
- **Wish cooldowns**: after a dragon grants a wish, that ball set's timer
  runs (Earth 24h, Namek 48h, Super 72h by default, each with its own
  knob). While it runs, the dragon refuses the wish and an assembled altar
  refuses to summon, both telling you how long is left. Timers run on
  wall-clock or playtime, per account or shared server-wide - and with
  DMZ Characters Plus installed, the `personalCooldownScope` knob keys
  each character slot to its own timer or keeps one timer across them.

`dragonminez-cultivation` (realms, meditation, alchemy) builds on this mod's
stat surface - that dependency points one way, and this mod never needs
realms to work on its own.

## Dependencies

| | Mod | Why |
|---|---|---|
| Required | Minecraft | — |
| Required | Forge | — |
| Required | DragonMine Z | The mod this addon extends (1.20.1-2.2.1 pack build) |
| Optional | DMZ Sparking | Overlapping features are replaced by this mod where both exist |
| Optional | Xaero's Minimap and World Map | Quest markers, route hops and radar balls pin transient gold waypoints on the maps |

JourneyMap is not supported: the pack ships no JourneyMap jar, so the map
surface is Xaero's. If a pack ever adds JourneyMap, a bridge can follow.

## Status

Early development: the fork's identity, build and stat-surface foundation
are in place (decimal resource pipeline with a configurable rounding step,
mixin infrastructure proven by GameTest); the Overhaul feature absorption
runs from this repo's issues.

## License

GNU General Public License v3.0 — see [`LICENSE`](LICENSE).
Based on Dragon Mine Z: Overhaul by lirou-coder; see [`NOTICE`](NOTICE) for
the full attribution. Copyright (c) 2026 Bitwise Madness.

## AI disclosure

Parts of this project were written with the assistance of AI coding tools.
AI-assisted code, data and documentation ship only after human review by the
maintainers.
