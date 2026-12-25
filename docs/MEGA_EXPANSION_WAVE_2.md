# Mega Expansion Wave 2 — implementation contract

Baseline: `215ca2d` (Minecraft 1.21.4, Java 21, Fabric).

This document records the audited integration points and acceptance criteria for the expansion. It deliberately does not claim that the features below are implemented.

## Existing systems to extend, never duplicate

- Combat: `KillAuraModule`, `ElytraTargetModule`, `CriticalsModule`, `RotationManager`, `NeuroTrainingManager`.
- Player: `ChestStealerModule`, `ItemScrollerModule`, `FreecamModule`, `MiddleClickPearlModule`, `MiddleClickFriendModule`.
- Render: `PotionHudModule`, `ChinaHatModule`, `JumpCirclesModule`.
- Composition root: `core/ClientBootstrap.java`.

## Neuro 2.0 acceptance criteria

A trained profile must retain bounded, multidimensional samples or fixed-size aggregates for:
- rotation speed by target distance and angular error;
- yaw/pitch micro-jitter distribution;
- overshoot and settle response near the target;
- mouse-sensitivity GCD quantization.

Training and profile selection remain RAM-only. The active profile must be consumed by the single KillAura rotation path; a profile that only changes displayed statistics is not considered trained behavior. Sampling must use bounded primitive storage and must not allocate in tick/render hot paths. Disconnect, world change, Panic, and Unload must stop training and remove its local training actor.

## HUD acceptance criteria

Watermark, Keybinds, and StaffList belong to the HUD category and must be registered exactly once. They must use the existing HUD positioning/editor path and shared theme palette. Staff detection must be conservative: display only explicit tab/player-list evidence, avoid asserting permissions from an untrusted name prefix alone, and reset cached entries on world change.

PotionHud, ChinaHat, and JumpCircles must preserve their current settings and lifecycle behavior while improving layout/rendering. First-person camera obstruction is not acceptable.

## Player QoL acceptance criteria

AutoSwap and AutoEat must route inventory actions through the existing inventory action guard, use bounded delays, and restore the prior selected slot/offhand state when interrupted. ChestStealer and ItemScroller must share item-value rules rather than duplicating inconsistent filters. Freecam must not leak detached input into the real player. Middle-click actions must restore state on disable, disconnect, world change, Panic, and Unload.

## Combat acceptance criteria

Combat changes must use the existing KillAura and ElytraTarget paths. Sprint reset must occur in the same attack transaction and respect the selected Legit/Packet mode. Elytra actions must be gated by valid target, flight state, cooldown, and available inventory. Shield-break swaps must restore the previous hotbar selection even if the attack is interrupted.

## Release gate

- No duplicate module registrations or legacy 1.12 code.
- No disk I/O, temporary collections, regex compilation, or object construction in tick/render hot paths.
- No `mc.getServer()` or singleplayer-only behavior.
- Every module resets transient state on disable and world change; Panic/Unload uses the same reset path.
- Update `docs/MODULES_OVERVIEW.md`, run the repository Build and verify workflow, and merge only after all required checks are green.
