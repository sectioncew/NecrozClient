# NecrozClient

**Necrozd** is a client-side Minecraft mod for **Minecraft 1.21.4**, built with **Fabric** and **Java 21**.

| Property | Value |
|---|---|
| Minecraft | 1.21.4 |
| Loader / API | Fabric Loader, Fabric API |
| Java | 21 |
| Gradle | 8.12 |
| Mod ID | `necrozd` |
| Main package | `com.necrozd.client` |

The project is multiplayer-first. Runtime behavior uses the client and the server-synchronized game state; it does not depend on an integrated/single-player server.

## Features

### Interface and HUD
- **Bento / Crimson Spider Lily ClickGUI**: compact modular interface with search, categories, module settings, theme support and configurable GUI scale.
- **HUD Editor**: drag-and-drop widget layout, resizing, grid snapping, reset controls and normalized positions that survive resolution changes. Magnetic snapping helps align widgets cleanly.
- HUD modules include target information, armor, effects, coordinates, key states, FPS and performance information.

### Storage and safety
- **ClientStorage** keeps client data under `gameDir/necrozd/`, with validated configuration data and atomic file replacement through the safe-file layer.
- The runtime is RAM-first: tick/render hot paths avoid disk access; persistent writes are performed outside those paths.
- **Panic mode** can be activated with **F12**, `.panic`, or `.unload`. Its layered response isolates in-memory client state and hides the client data directory while active. Panic behavior is a local privacy/visibility measure, not a guarantee that files or process memory are forensically erased.

### Commands
Dot commands are available through the in-game command interface, with Tab completion:

- `.cfg` — configuration management
- `.friend` — friend list
- `.staff` — staff list/tools
- `.spec` — spectator utilities
- `.macros` — macro management
- `.bind` — keyboard and mouse bindings (including LMB / RMB / MMB and MOUSE4–MOUSE8)
- `.itembind mode <normal|smart|maximum>` — ServerItems operating mode
- `.itembind auto <item> <on|off>` — per-item automation toggle
- `.itembind` — ServerItems action bindings
- `.gps` — waypoint/navigation utilities
- `.neural` — adaptive combat profile status and management
- `.help` — command help

### Combat and network synchronization
- Unified **KillAura** combat module replaces the former NeuroAura, AimAssist and TriggerBot cards. Rotation profiles include Neural, Smooth, Snap and TriggerOnly, with configurable aim speed, overshoot, micro-jitter and Silent / Focused / Off movement correction.
- KillAura exposes attack/rotation ranges, Smart Fall Crits, player/invisible/mob targeting and wall-visibility controls. Friend and AntiBot checks remain part of target validation.
- Sprint Reset offers Legit, Fast, Rage and Off modes; server presets select Legit for Funtime / SpookyTime / Legit, Fast for HolyWorld / PvP and Rage for Blatant.
- RotationManager quantizes packet rotation deltas to the current Minecraft mouse-sensitivity grid. Legacy neuro_aura, aim_assist and trigger_bot profile/bind identifiers resolve to kill_aura.
- FlagDetector remains an internal system controller and is intentionally omitted from the ClickGUI module cards.
- Target tracking and TargetHUD support invisible players, with an explicit visibility indicator.
- TargetHUD can read server-published below-name **Scoreboard HP**, falling back to entity health when no usable score is available.
- **360° Movement Fix** preserves the intended world-space movement direction while silent rotations are active.
- **ServerItems** provides server-specific item actions with keyboard/mouse binds; inventory actions are paced and synchronized through normal client interaction packets.
- **NeuralCombatEngine** is an adaptive, RAM-first controller used by KillAura. It updates bounded model parameters during runtime; loading and saving the profile are explicit operations.

### Stage 8B — Recon and quality of life
- **Storage ESP** scans loaded chunks only, highlights storage block entities and configured blocks, supports a 16–96 block range and Anti-Fake filtering.
- **.search** manages block identifiers with add/remove/list/clear/reset, Tab completion and atomic persistence at `gameDir/necrozd/data/search_blocks.json`.
- **Trajectories** renders predicted paths for active projectile entities and marks block impact positions; Wind Charge impact radius is configurable.
- **Auto Reconnect** adds a configurable 1–30 second reconnect countdown with Reconnect Now and Cancel controls; ban/invalid-name disconnects are excluded.

### ServerItems mode controls (Stage 8 foundation)
- ServerItems now exposes Normal / Smart / Maximum mode selection, per-item automation toggles and per-item HP, enemy-distance and cooldown settings.
- Existing manual key/mouse actions remain paced through InventoryActionGuard in Normal and Maximum; Smart suppresses manual action polling and retains the opt-in nearby-invisible-player Explicit Dust trigger.
- Bundle extraction is exposed as a persisted setting; automated bundle-content extraction and the remaining Stage 8 combat/recon modules are not yet enabled in this increment.

## Build

Requirements: **JDK 21** and the Gradle wrapper included in the repository.

On a local machine:

```bash
./gradlew --no-daemon clean build
```

On Windows:

```powershell
.gradlew.bat --no-daemon clean build
```

The same build is checked by GitHub Actions using `.github/workflows/build.yml`. Open a pull request or push a change to run the repository CI workflow. Download the generated JAR from the workflow artifact when the workflow publishes one.

## Install

1. Install Minecraft 1.21.4 with Fabric Loader.
2. Launch the game once so the instance directories are created.
3. Copy the built NecrozClient JAR into that instance's `mods` directory.
4. Ensure a compatible Fabric API version is also present.
5. Start the Fabric profile.

## Project layout

- Mod ID: `necrozd`
- Java package: `com.necrozd.client`
- Client data: `gameDir/necrozd/`
- Build system: Gradle 8.12 with Fabric Loom 1.10.1

See [CHANGELOG.md](CHANGELOG.md) for the Stage 1–7.1B development summary, [SCOPE.md](SCOPE.md) for project boundaries, and [SECURITY.md](SECURITY.md) for the security policy.
