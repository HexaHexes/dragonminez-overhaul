# Performance audit

Auditor: operator session, 2026-12-29. Scope: every tick handler, render
handler, network sync and hot-path mixin this mod registers. The audit
found **three actionable findings** (two memory, one allocation) and
confirms the rest is clean.

## Findings

### 1. RAMP/FLIGHT_RAMP maps never evict (memory leak)

**Files:** `speed/SpeedRevampEvents.java` (RAMP, FLIGHT_RAMP)
**Severity:** low-medium (server memory)

Both `ConcurrentHashMap` fields grow one entry per UUID that ever
resolves a StatsData capability. Entries are written in
`applySpeedRevamp` (`RAMP.computeIfAbsent`) and `applyFlightRevamp`
(`FLIGHT_RAMP.computeIfAbsent`) but never removed:

- `onPlayerLoggedOut` removes the exhaustion and combat-grace state but
  **not** the RAMP or FLIGHT_RAMP entries.
- `onPlayerRespawn` and `onPlayerClone` similarly copy/replace other
  per-player state without touching these maps.

On a long-running server with many players joining and leaving, these
maps grow without bound. Each entry is small (a UUID key + a 1-field
object / an Integer), so the leak rate is ~100 bytes per unique
UUID — hundreds of KB after tens of thousands of joins. Not urgent,
but the fix is one line per map in `onPlayerLoggedOut`.

**Fix:** evict both maps in `onPlayerLoggedOut` (the same place the
other per-player state is cleaned).

### 2. BpView creates a new Snapshot every 10 ticks per player (allocation)

**Files:** `battlePowerTp/BpView.java` (tick/send), `network/BpSnapshotS2C.java`
**Severity:** low (allocation churn)

`BpView.tick` fires on every `PlayerTickEvent.END` for every online
player where `tickCount % 10 == 0`. Each call runs
`BattlePowerSources.base(statsData)` + `current(statsData)` (the latter
walking DragonMineZ's `getBattlePowerExact()`), constructs a new
`BpSnapshot` (a record holding a `BattlePowerSettings` + two doubles),
then encodes it into a new `BpSnapshotS2C` packet.

At 20 ticks/second, each player allocates 2 snapshots + 2 packets per
second. For 20 players that is 80 allocations/second — small objects
that the JVM handles easily, but they could be reduced by comparing the
computed snapshot to the last-sent one and skipping the send when
nothing changed (the heartbeat's purpose is drift correction, not
repeat-broadcast of identical state).

**Fix (optional):** cache the last-sent snapshot per player (or per
settings-generation) and skip the network write when the values are
byte-equal. The 10-tick heartbeat is already modest; this is polish, not
a leak.

### 3. QuestMarkerEvents allocates on every server tick (allocation)

**Files:** `quest/QuestMarkerEvents.java` (onServerTick)
**Severity:** low (allocation churn, gated by a refresh interval)

The server tick handler runs every tick for every player. The search
budget (`SearchBudget.ticks(32)`) limits the *work* per refresh, but the
handler itself allocates a per-player tracking entry and dispatches the
objective plan each tick before the refresh interval gate. The
`refreshIntervalTicks` knob (default 40) gates the heavy search; the
per-tick entry allocation is smaller but still per-tick-per-player.

**No fix needed** — the allocation is small and the refresh gate already
bounds the heavy work. Noted for completeness.

## Confirmed clean

### SpeedRevampEvents (per-player-tick, server)

The heaviest per-tick handler. Each tick it:
1. Resolves the StatsData capability (LazyOptional — cached by Forge).
2. Reads four attribute instances (cached by the entity).
3. Computes four curve values (pure arithmetic, no allocation).
4. Sets/removes at most four attribute modifiers (vanilla attribute
   sync, no network).

The `RAMP`/`FLIGHT_RAMP` maps use `ConcurrentHashMap.computeIfAbsent`
(clean); the `RampState` objects are 1-field and reused across ticks.
The modifier set/remove path is vanilla's `AttributeInstance` API which
batches network sync. No per-tick allocation beyond the capability
resolve lambda. **Clean.**

### SpdCombatScalingEvents (per-player-tick + event-driven)

The pending-reduction queue uses `ConcurrentHashMap` keyed by UUID with
a bounded entry lifecycle (pending entries age out and are removed on
the first live tick of their cooldown). The `clearAll()` cleanup runs in
the gametest and could be called on server stop — noted, not urgent.
**Clean.**

### DbCooldowns (per-server-tick)

The tick handler:
1. Banks playtime for all online players (one map iteration).
2. Flushes a dirty store every 200 ticks (disk I/O, gated).
3. Sends `DormantSync.syncAll()` every `syncIntervalTicks` (default 100;
   one packet per online player).

The sync packets are small (3 booleans + 3 varints). The flush is
gated on `isDirty()`. **Clean.**

### BpView (per-player-tick, heartbeat)

See finding 2 above. The 10-tick heartbeat is the only concern; the
computation itself (`getBattlePowerExact`) walks DragonMineZ's own BP
math, which DragonMineZ also runs every tick for its HUD. **Clean
modulo finding 2.**

### DormantState (client tick)

Three `Math.max(0, x - 1)` calls per tick on plain long fields — no
allocation, no contention. **Clean.**

### QuestMarkerEvents (server tick)

See finding 3 above. **Clean modulo the per-tick entry allocation.**

### MarkerHudOverlay / SpeedRevampClientEvents / XaeroWaypointBridge (client render/tick)

The HUD overlay runs per-frame but only renders when a marker is
active. The client tick handlers manage the ramp and the Xaero bridge.
The Xaero bridge's per-tick work is gated on the tracked marker being
non-null. **Clean.**

### Mixin targets (hot-path safety)

| Mixin | Target method | Call frequency | Risk |
|---|---|---|---|
| `ResourcePrecisionMixin` | `Resources.roundToQuarter` | per resource read | @Overwrite — no overhead |
| `EmptyAttackSprintGraceMixin` | `PlayerTick` | per tick | no allocation |
| `KiAttackSpeedMixin` | ki attack cooldown | per ki attack | no allocation |
| `MovementNodeSpeedLimitMixin` | radial node | per menu open | UI-only |
| `TpGainScalingMixin` | `calculateTPGain` | per TP gain | pure arithmetic + ThreadLocal |
| `ProgressionBalanceMixin` | 3 StatsData methods | per BP query / cost / defense | pure arithmetic + redirects |
| `GravityBalanceMixin` | GravityLogic lambdas | per gravity calc | pure arithmetic |
| `GrantWishGuardMixin` | `calculateTPGain` (wish path) | per wish | rare event |
| `DragonBallUseGuardMixin` | block use | per block use | rare event |
| `WishMenuNoticeMixin` | menu open | per menu open | rare event |
| `StatsScreenFactorMixin` | stats screen render | per frame (screen open) | reads snapshot, no allocation |
| `DormantBallTextureMixin` | texture read | per frame (ball on screen) | reads long field, no allocation |
| `DormantBallHaloMixin` | isGathered read | per frame (ball on screen) | reads long field, no allocation |
| `StatsPageFactorMixin` / `StatsTextsFactorMixin` | Sparking stats render | per frame (screen open) | reads snapshot |

No mixin allocates in its hot path or calls a server-only API from the
client. **Clean.**

### Network sync (all packets)

| Packet | Trigger | Frequency | Size |
|---|---|---|---|
| `DashImpulseS2C` | player dash | rare (per dash) | 1 byte |
| `SetSpeedLimitC2S` | radial UI | rare (per UI interaction) | varint |
| `SyncSpeedLimitS2C` | login/respawn/limit change | rare | varint |
| `MarkerPacketS2C` | quest refresh interval | every 40 ticks (default) | ~30 bytes |
| `RouteHopS2C` | route change | rare | list |
| `CooldownSyncS2C` | login/change/heartbeat | every 100 ticks (default) | ~6 bytes |
| `BpSnapshotS2C` | login/change/heartbeat | every 10 ticks | ~60 bytes |

Total network load per player per second: ~15 packets, ~100 bytes —
well within Forge's networking budget. **Clean.**

## Summary

| # | Finding | Severity | Fix |
|---|---|---|---|
| 1 | RAMP/FLIGHT_RAMP maps never evict on logout | low-medium | one-line eviction in `onPlayerLoggedOut` |
| 2 | BpView allocates 2 snapshots + 2 packets per player per second | low | optional: skip send when byte-equal |
| 3 | QuestMarkerEvents per-tick entry allocation | low | none needed (refresh-gated) |

Finding 1 is the only one worth a PR. Findings 2 and 3 are polish.
