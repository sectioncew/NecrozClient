# NecrozClient (NecrozDLC)

Version: **0.8.1**. Platform: Minecraft 1.21.4, Fabric Loader 0.16.14, Fabric API 0.119.2, Yarn mappings 1.21.4+build.8, Java 21. Build tooling: Gradle 8.12 and Fabric Loom 1.10.1. Distributed as a single client-side Fabric mod JAR.

---

## About

NecrozClient is a client-side Minecraft project with a modular architecture. The client includes modules for movement, player utilities, rendering, HUD and miscellaneous features. Module configurations and UI preferences are managed by the client configuration system.

---

## Architecture

- Central module registry with duplicate ID/name checks, an immutable cached tick snapshot, and isolated module execution.
- Built-in modules are registered before configuration is restored.
- Isolated tick and render paths: a failing module is logged and disabled without affecting the others.
- Validated Boolean, Number and Mode settings, automatically persisted via the config manager.
- Versioned JSON config with a size limit, per-setting validation, refusal to overwrite malformed or unsupported files, and atomic replacement where supported.
- UI preferences are stored separately from module settings.
- Lazy-initialized `ClientPreferences` singleton with thread-safe double-checked locking.

---

## Modules

The in-game module browser groups features into combat, movement, player, rendering, HUD and miscellaneous categories. The full current module list is available in the client.

---

## Interface and HUD

- Right Shift opens the module menu; Right Alt opens HUD Studio.
- Search, category tabs, click-to-toggle, right-click to edit module settings, themes, RU/EN language toggle and adjustable GUI scale.
- Per-module settings screen with sliders, keyboard input and reset controls.
- HUD widgets use theme-aware backgrounds.
- HUD Studio supports dragging, resizing, grid snapping and reset controls. Positions adapt to resolution changes.

---

## Build and test

Requirements: JDK 21. The Gradle Wrapper pins Gradle 8.12. From the project directory run:

```bash
./gradlew --version
./gradlew --no-daemon clean build
```
