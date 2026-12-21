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
- HUD Editor retains center/grid snapping and now has a reset-all action in addition to right-click reset for an individual widget.

### Persistence and Panic
- `MemoryOnly` is a toggle module. While active, module configuration and named profiles are kept in RAM; SafeFiles rejects disk reads/writes and profile operations use an in-memory map.
- Panic disables active modules, clears StorageESP and Trajectories caches, resets RotationManager/GpsManager and related client state, closes ClickGUI/HUD Editor, and blocks module binds until recovery.

### Render hot path
- JumpCircles precomputes its 48-segment sine/cosine ring table once at class initialization.
- WallhackRenderer computes the maximum distance threshold once per render pass rather than once per entity.
- EspRenderer's dispatch path remains allocation-free at the call site; no per-frame texture creation was introduced.

## Verification notes
- GitHub Actions is the authoritative build environment for this branch. The current head still requires a successful full workflow before merge.
- No custom NecrozClient lines are currently added to the vanilla F3 debug text, so Panic has no client-owned F3 line to filter. Vanilla debug information is left intact.
- In-game interaction and multiplayer server behavior still require runtime validation beyond compilation.
