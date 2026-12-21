# Changelog

## Stage 8B — Recon and quality of life
- Added Storage ESP for loaded storage block entities and configured blocks, with 16–96 block range and Anti-Fake filtering.
- Added `.search add/remove/list/clear/reset`, Tab completion and atomic JSON persistence in `gameDir/necrozd/data/search_blocks.json`.
- Added trajectory prediction and impact markers for active projectile entities, with configurable Wind Charge radius.
- Added Auto Reconnect countdown controls and exclusions for ban / invalid nickname disconnects.


## Stage 8 — ServerItems mode controls (foundation increment)

- Added Normal / Smart / Maximum mode selection to ServerItems.
- Added per-item automation toggles and configurable HP, enemy-distance and cooldown settings for all seven special-item actions.
- Added `.itembind mode <normal|smart|maximum>` and `.itembind auto <item> <on|off>`, including Tab completion and help text.
- Preserved InventoryActionGuard pacing for manual actions. Smart mode currently retains the opt-in invisible-player Explicit Dust trigger.
- Added the Bundle Extract preference, but bundle-content extraction, WindMaceCombo, Trajectories, StorageESP/.search and AutoReconnect remain outstanding and are not represented as implemented.



## Stage 7.1B — Unified combat center and runtime cleanup

- Consolidated NeuroAura, AimAssist and TriggerBot registration into the single kill_aura Combat module with Neural / Smooth / Snap / TriggerOnly rotation profiles and grouped rotation, combat and target controls.
- Added Legit / Fast / Rage / Off sprint-reset modes and mapped Funtime, SpookyTime, HolyWorld, Legit, PvP, Blatant and Default presets to their configured sprint-reset behavior.
- Added mouse-sensitivity GCD quantization to packet rotation deltas in RotationManager.
- Preserved legacy combat IDs for JSON profile loading, module lookup and .bind; TargetTracker now exposes one shared combat target.
- Hid FlagDetector from ClickGUI while retaining its internal correction/pause service and Panic reset lifecycle.
- Updated the project feature summary and retained the existing UI, HUD, storage and multiplayer-first foundations.

This changelog summarizes the repository milestones. It is a feature-level overview rather than an exhaustive list of every commit.

## Stage 5 — Combat and network synchronization

- Added invisible-player awareness to target tracking, combat targeting, tracers and TargetHUD.
- Added TargetHUD support for server-published below-name Scoreboard HP, with a safe fallback to entity health.
- Added silent-rotation movement correction with Silent, Focused and Off modes (360° Movement Fix).
- Paced inventory interactions and synchronized them through the client interaction manager.
- Added the adaptive `NeuralCombatEngine` for NeuroAura, with bounded in-memory adaptation and explicit profile load/save/reset/status commands.
- Added the `.neural` dot command.

## Stage 4 — Client workflow and dot commands

- Expanded the dot-command system for configuration, friends, staff, spectator utilities, macros, key bindings, GPS/waypoints and help.
- Added command discovery and Tab-based completion.
- Connected command workflows to the client-side managers and persistent client storage.

## Stage 3 — Rendering and runtime performance

- Improved render-path efficiency with reusable/ring-buffered rendering data.
- Reduced transient allocations in frequently rendered HUD and visual components.
- Kept tick/render work RAM-first and moved persistence out of hot paths.

## Stage 2 — Client foundation and interface

- Consolidated the client architecture, module registration and configuration lifecycle.
- Expanded the ClickGUI and HUD presentation, including Bento / Crimson Spider Lily styling.
- Added the HUD Editor workflow with drag, resize, grid/magnetic snapping and persistent normalized layouts.
- Added the client storage foundation under `gameDir/necrozd/`.

## Stage 1 — Initial client structure

- Established the Fabric client project for Minecraft 1.21.4 and Java 21.
- Introduced the modular feature architecture, settings, event handling and initial HUD/UI components.
- Added the baseline build and configuration structure.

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
