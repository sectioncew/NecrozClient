# NecrozClient-main/SCOPE.md

# Project scope

## Project identity

NecrozClient is a Fabric cheat client for Minecraft 1.21.4, built with Java 21.
The mod ID is `necrozd` and the main Java package is `com.necrozd.client`.

The repository contains the complete client implementation and is maintained as
a multiplayer-first cheat client. Features operate through client-side state and
standard server-synchronized game data; an integrated-server implementation is
not part of the supported architecture.

## What the client does

- Combat assistance: KillAura with configurable rotation profiles
  (Silent / Smooth / Snap / None), target selection (distance / health / FOV /
  armor), attack timing (Smart 1.9 + CPS / Pure 1.9 Cooldown / Classic CPS),
  shield handling, sprint reset, range/wall/FOV validation, GCD-quantized
  rotation packets. Additional combat modules: Criticals, MaceSwap, WindMaceCombo,
  TargetStrafe, AimAssist, TriggerBot, HitBoxes, AutoCrystal.
- Movement: Scaffold, Speed, Fly, Velocity, NoPush, NoSlow, Jesus, SafeWalk,
  Elytra utilities (ElytraTarget, ElytraBoost), AutoSprint, AutoJump, NoJumpDelay,
  AirStuck, GuiMove.
- Player automation: AutoTotem, AutoArmor, AutoTool, AutoPotion, AutoExp,
  ChestStealer, ItemScroller, FastPlace, MiddleClickPearl, MiddleClickFriend,
  ServerItems (Normal / Smart / Maximum modes with per-item automation).
- Render / visuals: ESP, StorageESP, Wallhack, Tracers, Trails, Trajectories,
  TargetESP (Orbit / Dual Orbit / Frame / Ghost / Lightning / Scan / Discharge /
  Infinity), ChinaHat, JumpCircles, BlockOverlay, ViewModel, Cosmetics,
  KillEffects, AspectRatio, Fullbright, NoRender, NoHurtCam, HitColor, ItemPhysics,
  Particles.
- Misc: Disabler, FlagDetector, AntiBot, AutoReconnect, MemoryOnly, Panic,
  Optimization, PacketLogger (internal diagnostic, hidden from ClickGUI).
- NeuroAura: RAM-only adaptive rotation profile trained on bounded samples,
  consumed by the single KillAura rotation path.
- Server presets and anticheat-aware behavior: the client targets multiplayer
  servers including those running Grim, Vulcan, Matrix, Polar and other
  server-side checks. `ServerBypassManager` applies a per-server profile on join,
  and `DisablerModule` exposes per-anticheat toggles that the associated mixins
  read. Server presets (`funtime`, `spookytime`, `holyworld`, `legit`, `pvp`,
  `default`) configure module behavior for the servers they target.

## Maintained areas

- Modules registered by `ClientBootstrap.registerModules()`, grouped into HUD,
  Combat, Movement, Player, Render and Misc.
- Combat is consolidated in the registered `KillAura` module; historical combat
  IDs are compatibility aliases, not separate modules.
- Dot commands registered by `Commands.registerAll()`, with block search provided
  by `SearchCommand`.
- Bento / Crimson Spider Lily ClickGUI and HUD Editor, including layout alignment,
  snapping and persistence.
- RAM-first ClientStorage rooted at `gameDir/necrozd/`, with safe and atomic
  persistence.
- Panic activation and cleanup paths (F12, `.panic`, `.unload`).
- HUD and target tracking, including invisible-player presentation and
  server-published Scoreboard HP.
- Rotation/movement synchronization, inventory packet pacing and the adaptive
  combat profile used by KillAura.
- Rendering performance and allocation discipline in tick/render hot paths.

## Engineering constraints

- Preserve established UI, HUD, storage, panic and command behavior when making
  unrelated changes.
- Keep hot paths RAM-first and allocation-conscious: no disk I/O, temporary
  collections, color construction or regex compilation in per-tick/per-render
  callbacks.
- Persist data only through the safe-file/atomic replacement layer and outside
  hot paths.
- Keep network behavior within standard Minecraft client/server protocols; do
  not fabricate server-to-client packets and validate server-provided values
  before they affect client state.
- Do not introduce single-player-only stubs or calls to `MinecraftClient.getServer()`.
- Attack packet order must follow the 1.21.4 transaction described in
  `docs/STAGE_10.md`.
- Setting IDs must be unique per module; mixin descriptors must match Yarn
  1.21.4 and be registered in `necrozd.mixins.json`.
- Combat and movement code that emits rotation or movement packets must account
  for the server-side checks the client is targeting (see `DisablerModule` and
  `ServerBypassManager`).

## Build baseline

- Minecraft 1.21.4
- Fabric Loader 0.20.1
- Fabric API 0.119.4+1.21.4
- Java 21
- Gradle Wrapper 8.14.9
- Fabric Loom 1.12.7
- Mod ID `necrozd`
- Package `com.necrozd.client`

Build verification is performed by `.github/workflows/build.yml` using:

```bash
./gradlew --no-daemon --stacktrace clean build releaseArtifact
