# Project scope

## Project identity

NecrozClient is a Fabric client mod for Minecraft 1.21.4, built with Java 21. The mod ID is `necrozd` and the main Java package is `com.necrozd.client`.

The repository contains the complete client implementation and is maintained as a multiplayer-first client. Features operate through client-side state and standard server-synchronized game data; an integrated-server implementation is not part of the supported architecture.

## Maintained areas

- Modular client features, settings, lifecycle and configuration management.
- Bento / Crimson Spider Lily ClickGUI and HUD Editor, including layout alignment, snapping and persistence.
- RAM-first ClientStorage rooted at `gameDir/necrozd/`, with safe and atomic persistence.
- Panic activation and cleanup paths (F12, `.panic`, `.unload`).
- Dot-command workflows and Tab completion.
- HUD and target tracking, including invisible-player presentation and server-published Scoreboard HP.
- Rotation/movement synchronization, inventory packet pacing and the adaptive NeuroAura combat controller.
- Rendering performance and allocation discipline in tick/render hot paths.

## Engineering constraints

- Preserve established UI, HUD, storage, panic and command behavior when making unrelated changes.
- Keep hot paths RAM-first and allocation-conscious: no disk I/O, temporary collections, color construction or regex compilation in per-tick/per-render callbacks.
- Persist data only through the safe-file/atomic replacement layer and outside hot paths.
- Keep network behavior within standard client/server protocols and validate server-provided data.
- Do not introduce single-player-only stubs or calls to `MinecraftClient.getServer()`.
- Do not add anti-cheat bypasses, server-protection circumvention, stealthy automation, credential collection or unexplained network activity.

## Build baseline

- Minecraft 1.21.4
- Fabric Loader and Fabric API
- Java 21
- Gradle 8.12
- Fabric Loom 1.10.1
- Mod ID `necrozd`
- Package `com.necrozd.client`

Build verification is performed by `.github/workflows/build.yml`.
