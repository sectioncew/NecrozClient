# NecrozClient — справочник модулей

Срез регистрации: `ClientBootstrap.registerModules()` на базе main `5a620f6`. В композиционном корне перечислено **63 регистрации Module** (HUD 6, Combat 8, Movement 12, Player 13, Render 17, Misc 7). Источник истины — код регистрации; если число изменится, этот справочник нужно синхронизировать. `neuro_aura`, `aim_assist` и `trigger_bot` — legacy ID-алиасы `kill_aura`, а не отдельные классы модулей.

## HUD

HudModule, Coordinates, ArrayList, TargetHUD, Keystrokes, PotionHUD.

## Combat

NoFriendDamage, AntiBot, HitBoxes, KillAura, WindMaceCombo, MaceSwap, Criticals, TargetStrafe.

## Movement

AutoSprint, SafeWalk, ElytraBoost, GuiMove, AutoJump, NoJumpDelay, AirStuck, Speed, Fly, Velocity, NoPush, NoSlow.

## Player

FovChanger, AutoTotem, AutoPotion, AutoArmor, AutoTool, ChestStealer, AutoExp, ItemScroller, FastPlace, MiddleClickPearl, MiddleClickFriend, ServerItems, Freecam.

## Render

Fullbright, NoHurtCam, NoRender, ESP, TargetESP, JumpCircles, ItemPhysics, ViewModel, Wallhack, StorageESP, Trajectories, Tracers, Trails, ChinaHat, Particles, BlockOverlay.

## Misc

Optimization, Disabler, PacketLogger, FlagDetector, AutoReconnect, MemoryOnly, Panic.

## Dot-команды

Командный префикс — точка. Зарегистрированные группы команд включают:

- `.search add|remove|list|clear|reset` — список блоков поиска.
- `.config` / `.cfg` — профили: save, load, delete, list, info, preset, dir, reset.
- `.bind`, `.toggle` — управление биндами и модулями.
- `.gps` — серверные waypoint-точки и GPS HUD.
- `.panic`, `.unload` — Panic.
- Дополнительно: `.help`, `.friend`, `.staff`, `.spec`, `.macros`, `.itembind`, `.set`, `.neural`, `.lang`, `.theme`, `.verify`.

## Горячие клавиши

- **Right Shift** — ClickGUI.
- **F12** — Panic; клавиша восстановления настраивается в Panic.
- HUD Editor открывается из ClickGUI.

## Сборка

Minecraft 1.21.4, Fabric Loader 0.20.1, Fabric API 0.119.4+1.21.4, JDK 21, Gradle Wrapper 8.14.9, Fabric Loom 1.12.7.

```bash
./gradlew --no-daemon clean build
```

GitHub Actions workflow **Build and verify** выполняет сборку и проверку remapped production JAR.
