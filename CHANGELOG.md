# Changelog

## Release line — Minecraft 1.21.4

### Stage 12 — Core Visuals expansion
- Synced `feat/visuals-core-expansion` with the PR #28 baseline while retaining the optimized BlockOverlay implementation.
- Added hand-aware ViewModel transforms, per-hand settings, HMI pose presets, eat wobble control and swing freeze.
- Added tick-driven HitColor damage tint, cached ChinaHat physics/wave/gradient tables plus friend hats from the ClientStorage RAM cache, and a fixed event-driven particle ring.
- Added TargetESP Ghost/Lightning/Scan/Discharge/Infinity modes, JumpCircles Refraction/Pulse and Trails Prism on fixed buffers, plus cached projectile collision candidates once per tick.
- Added friend/enemy ESP masks, distance/entity caps and an optional depth-tested Chams pass with scoped GL-state restoration.
- Extended Panic cleanup and module documentation for the visual systems.


This file records the implemented repository milestones. The current source of truth for registered features is `ClientBootstrap.registerModules()`; the current command source of truth is `Commands.registerAll()` and `SearchCommand`.

### Stage 11 — release audit and documentation
- Audited historical branches and pull requests against the release baseline.
- Consolidated the module inventory and documented the current architecture and release toolchain.

### Stage 10 — combat core
- Consolidated combat targeting and attack scheduling in the single registered `KillAura` module.
- Added configurable CPS/delay scheduling, 1.9+ cooldown-aware timing, target validation, shield handling and sprint reset.
- Added vanilla mouse-sensitivity GCD quantization and Strict MoveFix in `RotationManager`.
- Legacy combat identifiers are compatibility aliases only; they do not represent separately registered modules.

### Stage 9 — client reliability and quality of life
- Hardened Panic lifecycle and reset behavior.
- Added ItemScroller inventory interaction controls and Criticals modes.
- Preserved the existing ClickGUI, HUD, HUD Editor and configuration workflows.

### Stage 8B — reconnaissance and quality of life
- Added StorageESP for loaded storage block entities and configured blocks, with range and Anti-Fake filtering.
- Added `.search add/remove/list/clear/reset`, Tab completion and atomic JSON persistence in `gameDir/necrozd/data/search_blocks.json`.
- Added projectile trajectory prediction and impact markers.
- Added AutoReconnect countdown controls and exclusions for ban / invalid nickname disconnects.

### Stage 8A — special items
- Added Bundle special-item handling and WindMaceCombo.
- Expanded ServerItems automation with configurable item actions and safety pacing.

### Stage 8 — ServerItems mode controls
- Added Normal / Smart / Maximum mode selection to ServerItems.
- Added per-item automation toggles and configurable health, enemy-distance and cooldown settings.
- Added `.itembind mode <normal|smart|maximum>` and `.itembind auto <item> <on|off>`, including Tab completion and help text.
- Preserved InventoryActionGuard pacing for manual actions.

### Stage 7.1B — unified combat center and runtime cleanup
- Consolidated the former combat feature identifiers into the single `KillAura` module with Neural / Smooth / Snap / TriggerOnly rotation profiles and grouped rotation, combat and target controls.
- Added Legit / Fast / Rage / Off sprint-reset modes and updated server presets.
- Added mouse-sensitivity GCD quantization to packet rotation deltas in RotationManager.
- Preserved legacy profile identifiers as compatibility aliases and exposed one shared combat target.
- Hid FlagDetector from ClickGUI while retaining its internal correction/pause service and Panic reset lifecycle.

### Stage 5 — combat and network synchronization
- Added invisible-player awareness to target tracking, combat targeting, tracers and TargetHUD.
- Added TargetHUD support for server-published below-name Scoreboard HP, with a safe fallback to entity health.
- Added silent-rotation movement correction with Silent, Focused and Off modes.
- Paced inventory interactions and synchronized them through the client interaction manager.
- Added the adaptive NeuralCombatEngine profile used by KillAura and the `.neural` management command.

### Stage 4 — client workflow and dot commands
- Expanded dot commands for configuration, friends, staff, spectator utilities, macros, key bindings, GPS/waypoints and help.
- Added command discovery and Tab-based completion.
- Connected command workflows to client-side managers and persistent client storage.

### Stage 3 — rendering and runtime performance
- Improved render-path efficiency with reusable and ring-buffered rendering data.
- Reduced transient allocations in frequently rendered HUD and visual components.
- Kept tick/render work RAM-first and moved persistence out of hot paths.

### Stage 2 — client foundation and interface
- Consolidated client architecture, module registration and configuration lifecycle.
- Expanded the ClickGUI and HUD presentation, including Bento / Crimson Spider Lily styling.
- Added HUD Editor workflows with drag, resize, grid/magnetic snapping and persistent normalized layouts.
- Added client storage under `gameDir/necrozd/`.

### Stage 1 — initial client structure
- Established the Fabric client project for Minecraft 1.21.4 and Java 21.
- Introduced modular features, settings, event handling and initial HUD/UI components.

## Earlier version notes

### 0.8.0
- Expanded the module registry and isolated module tick/render execution.
- Improved the module browser, per-module settings and HUD Studio interactions.
- Fixed setting-ID validation, startup initialization ordering and Auto Sprint state handling.

### 0.6.0
- Redesigned HUD visuals and improved per-widget scaling.
- Added Auto Sprint and retained the minimal Fabric runtime dependency set.

### 0.5.0
- Added HUD Studio, normalized widget positions, grid snapping and layout persistence.
- Added Keystrokes HUD and target health display.
- Reduced temporary render allocations and strengthened HUD layout validation.

### 0.4.0
- Added the module browser, search, categories, themes, language selection, GUI scaling and initial HUD modules.
