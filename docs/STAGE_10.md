# Stage 10 — Combat Core

## Scope and module ownership

Stage 10 consolidates combat automation in the existing `KillAuraModule`. The
`ModuleManager` intentionally aliases legacy IDs `neuro_aura`, `aim_assist`,
and `trigger_bot` to `kill_aura`; there are no separate TriggerBot or AimAssist
classes registered in this project. Empty duplicate modules are deliberately
not introduced.

## KillAura settings

| Setting | Default | Range / modes |
|---|---:|---|
| Range | 3.00 | 2.50–6.00, step 0.05 |
| AimRange | 1.20 | 0.00–3.00, step 0.10 |
| FOV | 360° | 10°–360°, step 5° |
| ThroughWalls | false | Boolean |
| WallRange | 2.50 | 2.50–6.00, step 0.05; visible only with ThroughWalls |
| RotationMode | Silent | Silent / Smooth / Snap / None |
| RotationSpeed | 90° | 15°–180° |
| AimPoint | Smart | Smart / Head / Chest / Nearest |
| MoveFix | Strict | Strict / Silent / Off |
| SortMode | Distance | Distance / Health / FOV / Armor |
| AttackTimingMode | Smart 1.9 + CPS | Smart 1.9 + CPS / Pure 1.9 Cooldown / Classic CPS |
| CPS | 9–14 | Paired range, 1–25 |
| Delay | 15–45 ms | Paired range, 0–250 ms |
| CooldownThreshold | 0.92 | 0.50–1.00 |
| SmartCrits | true | Boolean |
| OnlyCrits | false | Boolean |
| BreakShield | true | Boolean |
| UnpressShield | true | Boolean |
| ResetSprint | true | Boolean |
| Players / HostileMobs | true | Boolean |
| Animals | false | Boolean |
| Invisibles / Naked / IgnoreFriends / AntiBot | true | Boolean |

## Timing and attack validation

The click scheduler samples CPS and additional delay from bounded Gaussian
distributions, adds a small per-attack timing offset, and uses a monotonic
nanosecond deadline. Smart timing combines the click interval with the 1.9+
attack cooldown threshold; Pure 1.9 uses cooldown only; Classic CPS skips the
cooldown gate.

Before an attack, the module raycasts using the last rotation sent to the server
against the target's expanded bounding box. The expansion is adjusted using
available tab-list latency. The hit point must be within Range, or WallRange
when ThroughWalls is enabled.

## Attack packet order (1.21.4)

1. Release active shield use with `PlayerActionC2SPacket.RELEASE_USE_ITEM`.
2. If the target is blocking and facing the attacker, select a hotbar axe using
   `UpdateSelectedSlotC2SPacket`.
3. Send `ClientCommandC2SPacket.STOP_SPRINTING` when ResetSprint is enabled.
4. Send the entity attack through the interaction manager and swing the main hand.
5. Restore the original hotbar slot, sprint state, and held shield when the
   corresponding input remains active.

## Rotation and movement

`RotationManager` quantizes packet yaw/pitch deltas using the vanilla 1.21.4
mouse quantum `gcd = f * f * f * 1.2F`, where
`f = sensitivity * 0.6F + 0.2F`. Strict MoveFix rounds transformed movement
axes to the eight discrete WASD directions. Panic resets target state, click
deadlines, hotbar restoration state, RotationManager, and MoveFix.

## GUI

`RangeSetting` stores a paired minimum and maximum in one setting. ClickGUI
renders both handles on one track. `Setting.visibleWhen(BooleanSetting)`
provides conditional visibility for dependent settings such as WallRange.
