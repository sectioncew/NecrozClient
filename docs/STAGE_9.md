# Stage 9 — implementation status

## Implemented on `feat/stage-9-release`

### Modules and input hooks
- `MaceSwapModule`: switches to a hotbar mace during a falling attack and can restore the prior slot.
- `CriticalsModule`: `Packet` mode sends a short position/on-ground sequence before a grounded attack, checks headroom and restores sprint state; `MiniJump` checks collision space and water state.
- `ItemScrollerModule`: intercepts handled-screen mouse-wheel input and `Shift + left click`, quick-moving the hovered stack with a configurable delay.
- `TargetStrafeModule` and `AutoExpModule`: registered implementations from the initial Stage 9 pass.
- Existing `ChestStealerModule`, `JumpCirclesModule`, and `ViewModelModule` are reused, not duplicated.

### GUI and HUD
- ClickGUI retains module search, animated card expansion, and visible keybind labels; Tokyo Ghoul is available as a dark graphite/scarlet theme.
- HUD Editor retains center/grid snapping and snap guides; its reset-all action clears every saved widget position and scale, while right-click still resets one widget.

### Persistence and Panic
- `MemoryOnly` is a toggle module. While active, module configuration, named profiles, and UI preferences remain in RAM; SafeFiles rejects disk reads/writes and profile operations use an in-memory map. Disabling the mode flushes pending state through atomic writes.
- Panic activates from F12 or `.panic` / `.unload`, disables active modules, clears StorageESP and Trajectories caches, resets RotationManager/GpsManager and related client state, closes ClickGUI/HUD Editor, and blocks module binds until F12 recovery.

### Render hot path
- JumpCircles precomputes its 48-segment sine/cosine ring table once at class initialization and uses that table in the render loop.
- WallhackRenderer computes the squared maximum-distance threshold once per render pass and reuses it for every entity.
- EspRenderer's dispatch path does not create per-frame textures or temporary collections.

## Verification notes
- GitHub Actions is the authoritative build environment for this branch. The latest verified build workflow completed successfully; runtime behavior still requires in-game multiplayer validation.
- No custom NecrozClient lines are currently added to the vanilla F3 debug text, so Panic has no client-owned F3 line to filter. Vanilla debug information is left intact.
- In-game interaction and multiplayer server behavior still require runtime validation beyond compilation.
