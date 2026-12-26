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
  refuses to summon, both telling you how long is left - and the set's
  placed balls look dormant to you alone, while anyone without an active
  cooldown sees them normally (owner-directed addition; Sparking's stone
  look where Sparking ships it). Timers run on wall-clock or playtime, per
  account or shared server-wide - and with DMZ Characters Plus installed,
  the `personalCooldownScope` knob keys each character slot to its own
  timer or keeps one timer across them.
- **Quest markers**: an arrow on your HUD points at the tracked quest's
  next objective - structure, biome, dimension entry, coordinates, the
  NPC to talk to, the escort destination or the enemy to defeat - with
  the distance and a "here" the moment you arrive. With a Dragon Radar
  held, every ball it tracks pins on your map. Absorbs DMZ Quest Markers
  and DMZ Radar Waypoints: with this mod installed, remove both source
  mods.

- **Battle power TP scaling** (in progress, charter issue #42): TP gains
  scale with battle power through three configured anchors - a power curve
  in log space between them, the exponent derived from the anchor pair
  rather than configured. Invalid anchors fall back to the balanced
  defaults and say so once; the cap clamps when set. The maths and the
  config landed first (issue #43); the award pipeline follows.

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
| Optional | Better Dragon Balls | Its wish menu hears the cooldown verdict when the session opens; the spend rules work with or without it |

JourneyMap is not supported: the pack ships no JourneyMap jar, so the map
surface is Xaero's. If a pack ever adds JourneyMap, a bridge can follow.

## Compat layers

The integrations with the other DragonMine Z mods ship as small, gated
mixin sets (charter issue #36 step 4). A layer that targets a mod a target
does not ship is documented here and stays off: no mixins into absent
classes, no boot output, no crash.

### Better Dragon Balls - live where it ships

`DragonMineZ-Better-Dragon-Balls-1.2.0.jar` sits in the pack's gate server
today (absent from the public server and the client). When BDB is on the
classpath, `dragonminez_overhaul.compat.mixins.json` applies its set
through `BdbCompatPlugin`, which probes BDB's `WishMenuBinding` class by
name: BDB absent means every mixin in the set is skipped and the boot is
byte-quiet (a CI check greps the boot log to enforce this); BDB present
means the set applies and every apply logs one `compat mixin applied`
line - the boot-log evidence for the gate proof.

The spend rules themselves need no BDB mixin: the wish guard's deferred
commit spends exactly one cooldown per confirmed session (one packet
carries every pick of a three-wish Porunga session), and a selection BDB
rejects - menu mismatch, eligibility, inventory space, reservation - leaves
the grant body before its grant point, spending nothing. The mixin the
layer ships surfaces that same verdict when BDB's wish session opens, so a
blocked player hears it at menu-open instead of after picking and
confirming.

Verified against BDB 1.2.0. If the pack ever bumps BDB: the gate probes the
target class by name, so a renamed class keeps the layer off (one warning
in the boot log), while a reshaped method fails the boot loudly by design.
Before shipping a bump, boot the gate server with the new pair and check
the apply lines in its log, plus the two wish-session gametests.

### Disabled layers (absent from every pack target)

These provider mods ship in no target this mod builds for, so their
layers are decisions rather than mixins:

- **Dragon Block Noea** (`noeabosses`): the source mod's Noea wish paths
  stay unabsorbed. Re-enable checklist: add the jar to the pack, write the
  gated set against Noea's real wish flow (the `mixin/compat` config +
  plugin pattern), pin its file id in the build script the way DMZ's is,
  and carry the junit + gametest proofs the other layers have.
- **DMZ Plus** (`dmzplus`): the SUPER set's provider-gated answer is the
  live behaviour - `/dragonball cooldown ...` reports that no Super
  provider ships. Re-enable checklist: wire the provider probe the way the
  character-slot integration did (issue #53) and re-verify the SUPER knob
  end to end.
- **DMZ Ultra** (`dmzultra`): Ultra's space-set wishes are out of scope.
  Re-enable checklist: catalogue the sets Ultra adds, re-check the identity
  suffix shapes against its real classes, then follow the same gated-set
  pattern.
- **DMZ Characters Plus** is already integrated the API-only way (issue
  #53) - no mixins into it, so `personalCooldownScope` works wherever the
  mod ships and degrades to the account path where it does not.

### Curios

Curios is present in the pack but this mod uses none of it: no probes, no
integration.

## Knobs

The defaults reproduce the absorbed mods' behaviour: markers on, the HUD
on, waypoints gold. Turning the master switches off (`markers.enabled`,
`hud.enabled`, `map.xaero.enabled`, `radarWaypoints.enabled`,
`storyBridge.enabled`) makes the pack behave as if DMZ Quest Markers and
DMZ Radar Waypoints were absent - nothing renders, nothing reads, no
waypoints pin.

| Knob | Default | What it does |
|---|---|---|
| `markers.enabled` | true | Master switch for the whole marker sync; off sends no packets and runs no searches |
| `markers.showNonLocationObjectives` | false | Kill counts and other location-less objectives also get a marker, at their best-known anchor |
| `markers.searchBudgetTicks` | 5 | Server ticks one player's search may spend per refresh; heavier work defers to the next cycle |
| `markers.cacheTtlMs` | 60000 | How long a located target stays cached before a re-search |
| `markers.refreshIntervalTicks` | 40 | How often the tracked quest is re-evaluated |
| `markers.arrivalRadiusM` | 6.0 | Distance at which the server reads the objective as arrived and stops sending |
| `routeGuide.enabled` | true | Cross-dimension objectives chain the space-pod destinations between here and there |
| `routeGuide.maxHops` | 4 | Longest pod chain offered; a longer route falls back to the plain marker |
| `routeGuide.cacheTtlMs` | 60000 | How long a computed route stays cached |
| `routeGuide.showLockedDestinations` | false | Locked pod stops may appear in a route, grayed like DragonMine Z's own menu |
| `storyBridge.enabled` | true | With DMZ Sparking installed, its current story target can lead the marker |
| `storyBridge.preferStoryOverQuest` | true | A present story target replaces the quest marker; off keeps the quest marker |
| `hud.enabled` | true | Master switch for the on-screen marker HUD |
| `hud.arrowScale` | 1.0 | Size multiplier for the direction arrow |
| `hud.showLabel` | true | The target's label under the arrow |
| `hud.showDistance` | true | The distance line, or "here" when you have arrived |
| `hud.distanceUnit` | blocks | `blocks` or `meters` |
| `hud.arrivalRadiusM` | 8.0 | Distance at which the HUD reads "here" |
| `hud.position` | top-center | Screen anchor: `top-center`, `top-left` or `top-right` |
| `map.xaero.enabled` | true | Transient gold waypoints on Xaero's minimap and world map |
| `map.waypointColor` | gold | Xaero waypoint color for markers and hops |
| `map.hopsAsWaypoints` | true | Route hops in your own dimension also pin on the maps |
| `map.clearOnLogout` | true | Waypoints drop when you log out |
| `radarWaypoints.enabled` | true | One waypoint per ball the held Dragon Radar tracks |
| `radarWaypoints.showEarth` | true | Balls show while the Earth radar is held |
| `radarWaypoints.showNamek` | true | Balls show while the Namek radar is held |
| `radarWaypoints.showFused` | true | Balls show while the fused radar is held |
| `radarWaypoints.color` | gold | Xaero waypoint color for the balls |
| `radarWaypoints.refreshTicks` | 1 | Client ticks between radar state re-reads |
| `dbCooldowns.enabled` | true | Master switch for the wish cooldown timers; off keeps DragonMine Z's stock wish flow and writes no timer data |
| `dbCooldowns.earthCooldownHours` | 24 | Earth set cooldown in hours (0..87600 = 0..3650 days) |
| `dbCooldowns.namekCooldownHours` | 48 | Namek set cooldown in hours (0..87600 = 0..3650 days) |
| `dbCooldowns.superCooldownHours` | 72 | Super set cooldown in hours (0..87600 = 0..3650 days) |
| `dbCooldowns.showCooldownMessage` | true | Tell the player how long is left when a wish is blocked |
| `dbCooldowns.dormantVisual` | true | While a player's cooldown runs, that player sees the set's balls as dormant stone (Sparking's stone look where Sparking ships it); other players see them normally - advisory only, the wish is still refused by the server |
| `dbCooldowns.syncIntervalTicks` | 100 | Server ticks between the cooldown clock syncs that keep the dormant visual fresh; login and every timer change sync at once |
| `battlePowerTp.enabled` | true | Master switch for the battle power TP scaling; false keeps DragonMineZ's stock TP awards (the factor stays 1.0 everywhere) |
| `battlePowerTp.source` | BASE_FORM | Which battle power scales the run: `BASE_FORM` (the underlying strength, transformations excluded) or `CURRENT_FORM` (the worn form counts) - the absorbed mod's `transformations off\|on` command sets exactly this |
| `battlePowerTp.curve` | PROGRESSIVE_POWER | The battle-power-to-multiplier mapping: `PROGRESSIVE_POWER` (curved through the anchors below) or `LEGACY_LINEAR` (one multiplier per million BP) |
| `battlePowerTp.stacking` | ADDITIVE | How two multipliers fold into one: `ADDITIVE` (the base counts once) or `MULTIPLICATIVE` (they compound) |
| `battlePowerTp.lowAnchorBattlePower` | 1000.0 | The low anchor: battle power that earns exactly the low multiplier; below it the multiplier scales in linearly from 1 |
| `battlePowerTp.lowAnchorMultiplier` | 1.1 | The low anchor's multiplier (must exceed 1) |
| `battlePowerTp.midAnchorBattlePower` | 10000.0 | The mid anchor's battle power (must sit above the low anchor) |
| `battlePowerTp.midAnchorMultiplier` | 1.25 | The mid anchor's multiplier (must exceed the low anchor's) |
| `battlePowerTp.targetBattlePower` | 1.0E9 | The target anchor's battle power (must sit above the mid anchor) |
| `battlePowerTp.targetMultiplier` | 100.0 | The target anchor's multiplier (must exceed the mid anchor's) |
| `battlePowerTp.maxBattlePowerMultiplier` | 0 | Hard ceiling on the multiplier; 0 = unlimited |

Timers persist under this mod's own storage name. On the first boot after
the Better Dragon Ball Cooldowns jar leaves the pack, its cooldown file
(`dmz_realtime_cooldowns.dat`, read once, never written) is carried over
when it exists; a pack where nobody wished carries nothing and starts
clean. Rolling back means re-adding the source jar - its file was never
touched. The absorbed mod's metadata says All Rights Reserved on CurseForge
while its jar says MIT; until the owner rules otherwise it was treated as
All Rights Reserved, so everything here is a clean-room re-implementation
from observed behaviour.
| `dbCooldowns.personalCooldownScope` | AUTO | `AUTO`, `ACCOUNT` or `CHARACTER`: which account a personal timer belongs to; the pack ships no character provider, so every value resolves to the account path |

## Commands

The absorbed Dragon Ball cooldown mod's command tree ships as
`/dragonball` with the `/dbcooldown` alias, at permission level 2 (the
source mod's gate). The runtime switches (`scope personal|shared`,
`timemode realtime|playtime`) persist in the timer data with every
remaining cooldown preserved, and `modes` displays the current pair.

```
/dragonball cooldown   get|reset|set   <set> [player|duration|confirm]
/dragonball duration   get|set         <set> [duration]
/dragonball scope      personal|shared
/dragonball timemode   realtime|playtime
/dragonball modes
/dragonball profile    <player> (inspect) | clear|assign <set> identity <word> | clear-all
```

Notes, all parity with the source mod:

- Durations accept `s`, `m`, `h`, `d` (for example `30s`, `12h`,
  `1d12h`), up to 3650 days; the set argument suggests the documented
  list.
- Destructive steps (`cooldown reset ...`, `profile clear ...`,
  `profile clear-all`) ask for an explicit `confirm` child first.
- Super operations are provider-gated: without Noea, DragonMineZ Plus
  or DMZ Ultra installed they answer the provider message and change
  nothing.
- In personal scope a console must name an online player for
  `cooldown get|reset|set`; shared scope answers the server-wide timer.
- `profile assign` (character identity binding) ships document-disabled:
  this pack carries no character provider, so it answers the
  no-provider message. The account paths (`clear`, `clear-all`,
  `identity account`) work.
- Feedback travels through lang keys under
  `commands.dragonminez_overhaul.dbcooldowns.*`. The source mod also
  ships German (`de_de`) translations; only our `en_us.json` is in
  scope here.

## Status

The fork identity, build, stat surface and wish cooldowns are shipped, and
the DMZ Quest Markers + DMZ Radar Waypoints absorption is complete: the
tracked quest's marker with its HUD arrow, the cross-dimension route
guide, the DMZ Sparking story-target bridge, the Xaero map waypoints and
the radar ball waypoints all run from this mod - the two source mods come
out of the pack. The remaining Overhaul feature absorption runs from this
repo's issues.

## License

GNU General Public License v3.0 — see [`LICENSE`](LICENSE).
Based on Dragon Mine Z: Overhaul by lirou-coder; see [`NOTICE`](NOTICE) for
the full attribution. Copyright (c) 2026 Bitwise Madness.

## AI disclosure

Parts of this project were written with the assistance of AI coding tools.
AI-assisted code, data and documentation ship only after human review by the
maintainers.
