# NECROZDLC — work-in-progress client for Minecraft

Version: **0.8.0**. Platform: Minecraft 1.21.4, Fabric, Java 21, Yarn mappings. Distributed as a single Fabric mod JAR; no separate launcher is required.

---

## About

This is a work-in-progress client-side project with a modular architecture. The current build registers more than 30 modules grouped into categories: movement, player, rendering, HUD, and others. The project focuses on providing convenience features and in-game advantages through automation, visualization, and interface customization. Module configurations are saved and restored on launch.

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

## Modules (categories)

- **Movement.** Automation of local actions.
- **Player.** Field of view, visual effects, and camera behavior.
- **Rendering.** Visibility in dark areas and visual effect adjustments.
- **HUD.** Coordinates, target health and armor, potion status, key states, FPS, and memory usage.

The full list of modules is available in the in-game browser.

---

## Interface and HUD

- Right Shift opens the module menu; Right Alt opens HUD Studio.
- Search, category tabs, click-to-toggle, right-click to edit a module's settings, six themes, RU/EN language toggle, and adjustable GUI scale.
- Per-module settings screen: drag slider with a visual track and keyboard input, Shift+Click (×10 step), Alt+Click (reset), and a "Reset all" button.
- HUD widgets use a consistent dark panel style with theme-aware backgrounds.
- HUD Studio: drag to move widgets, scroll to resize, right-click to reset size, grid snap (G), reset positions (R). Positions use normalized coordinates and survive resolution changes. Movement is held in memory during editing and saved on finish; size changes are saved immediately.

---

## Build and test

Requirements: JDK 21 and Gradle 8.12. In the project directory run:

```bash
java -version
gradle --version
gradle --no-daemon clean build
