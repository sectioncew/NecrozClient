# Changelog

## 0.8.0

### Added
- Module system expansion: registry supports 30+ modules with duplicate ID/name checks, an immutable cached tick snapshot, and isolated execution.
- Module browser with search and categories, per-module settings screen, and a "Reset all" button.
- Enhanced HUD Studio: drag-and-drop widgets, resize with the mouse wheel, grid snap (G), reset positions (R), and layout persistence.
- FPS caching in Watermark and Performance Monitor to display correct values on the first frames.
- Drag slider with a visual track and keyboard input for number settings; Shift+Click (×10 step) and Alt+Click (reset) shortcuts.

### Fixed
- Critical regex bug in module and setting ID validation that rejected IDs longer than two characters.
- Crash caused by early FabricLoader access before ClientPreferences was initialized.
- "Stuck" Auto Sprint state when the module was enabled.

### Improved
- Scalability of the registry and dispatcher: isolated tick and render paths; if one module fails, it is logged and disabled while the rest keep running.
- "Armor: none" displayed instead of "Armor 0".
- Epsilon-based boundary snapping for number settings.
- Adaptive panel sizing in the per-module settings screen for the current GUI scale.
- TAB key support to unfocus the search field in NecrozScreen.

## 0.6.0
- Redesigned HUD visuals in a consistent compact dark style with theme accents.
- Per-widget scaling via the mouse wheel in HUD Studio.
- Improved hit testing, drag bounds, release handling, reset behavior, and saved scale preferences in the HUD editor.
- Added Auto Sprint (Movement) with an option to pause while using an item.
- Minimal runtime dependency set: Fabric API and Fabric Loader.

## 0.5.0
- Added HUD Studio (opened with Right Alt or from the main GUI).
- Normalized HUD positions that adapt to window scale and resolution changes.
- Optional 4-pixel snap grid (G) and layout reset (R).
- Added Keystrokes HUD for local movement and jump keys.
- Added target health bar and aligned target panel geometry.
- Reduced temporary allocations when rendering potions, armor, and the target panel.
- Deferred HUD layout persistence until the editor is closed.
- HUD layout validation and screen-bound clamping.

## 0.4.0
- Added module browser, search, categories, themes, language, and GUI scale.
- Added six initial HUD modules and the client event bus.
