# Stage 9 — release notes

## Added modules

- `MaceSwapModule`: switches to a hotbar mace during a falling attack and can restore the prior slot.
- `CriticalsModule`: configurable `Packet` / `MiniJump` mode; `MiniJump` performs a client jump only while grounded. `Packet` deliberately does not forge movement packets.
- `TargetStrafeModule`: target-relative orbit movement with a basic edge guard.
- `AutoExpModule`: uses hotbar experience bottles while use is held or armor durability falls below a configurable threshold.
- `ItemScrollerModule`: registered module shell. Scroll interception is not implemented yet; vanilla wheel behavior is preserved.

## Reused existing modules

`ChestStealerModule`, `JumpCirclesModule`, and `ViewModelModule` already existed and were not duplicated. Their existing implementations remain in place.

## Known remaining Stage 9 work

Tokyo Ghoul GUI polish, HUD editor snap/reset, complete MemoryOnly integration, expanded Panic cache cleanup, full ItemScroller input interception, and render allocation profiling remain outstanding.
