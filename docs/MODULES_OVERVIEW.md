# NecrozClient — справочник модулей и команд

Источник истины: `ClientBootstrap.registerModules()`, `Commands.registerAll()` и `SearchCommand`. Обновлено для `feat/visuals-core-expansion`.

## Модули

Всего **73 регистрации Module**.

### HUD — 6
- HudModule
- CoordinatesModule
- ArrayListModule
- TargetHudModule
- KeystrokesModule
- PotionHudModule

### Combat — 11
- NoFriendDamageModule
- AntiBotModule
- HitBoxesModule
- KillAuraModule
- AimAssistModule
- TriggerBotModule
- WindMaceComboModule
- MaceSwapModule
- CriticalsModule
- TargetStrafeModule
- AutoCrystalModule — установка на обсидиан/бедрок и детонация кристаллов; расчёт взрывного урона учитывает расстояние, выборочную видимость через блоки, броню и toughness. Min Health и Max Self Damage блокируют опасные действия; легитная ротация опциональна.

### Movement — 15
- ScaffoldModule
- ElytraTargetModule
- AutoSprintModule
- SafeWalkModule
- ElytraBoostModule
- GuiMoveModule
- AutoJumpModule
- NoJumpDelayModule
- AirStuckModule
- SpeedModule
- FlyModule
- VelocityModule
- NoPushModule
- NoSlowModule
- JesusModule — Dolphin плавно удерживает игрока у поверхности; Solid добавляет тонкую клиентскую collision shelf для воды и лавы только под локальным игроком, не подменяя флаги движения.

### Player — 13
- FovChangerModule
- AutoTotemModule
- AutoPotionModule
- AutoArmorModule
- AutoToolModule
- ChestStealerModule
- AutoExpModule
- ItemScrollerModule
- FastPlaceModule
- MiddleClickPearlModule
- MiddleClickFriendModule
- ServerItemsModule
- FreecamModule

### Render — 19
- CosmeticsModule — локальная и friend-косметика (3D-крылья, нимб, аура) с Frustum Culling и анимацией от client tick.
- FullbrightModule
- NoHurtCamModule
- NoRenderModule
- EspModule — независимые маски/цвета друзей и врагов, дистанционный culling, лимит сущностей и опциональный scoped Chams pass.
- HitColorModule — tick-сэмплинг дельты здоровья/hurtTime и затухающий ARGB-тон для ESP.
- TargetEspModule — Orbit, Dual Orbit, Frame, Ghost, Lightning, Scan, Discharge и Infinity.
- JumpCirclesModule — Neon, Ripple, Minimal, Refraction и Pulse на фиксированном пуле из 24 колец.
- ItemPhysicsModule
- ViewModelModule — hand-aware first-person transforms, независимые L/R смещения, HMI-позы и отключение eat/swing wobble.
- WallhackModule
- StorageEspModule
- TrajectoriesModule
- TracersModule
- TrailsModule — Glow, Ribbon, Core и Prism на фиксированном пуле из 160 точек.
- ChinaHatModule — Physics/Wave/Gradient на предрассчитанных таблицах, адаптивной сегментации и friend hats из RAM-кэша ClientStorage.
- ParticlesModule — event-driven фиксированный пул с tick-update и одним render batch.
- BlockOverlayModule
- AspectRatioModule — 4:3, 5:4 и пользовательская проекция со сбросом масштаба при отключении.
- KillEffectsModule — локальная Cosmetic LightningEntity, электрические частицы, вспышка и звук при подтверждённой смерти сущности; сетевые пакеты не отправляются.

### Misc — 6
- OptimizationModule
- DisablerModule
- FlagDetectorModule
- AutoReconnectModule
- MemoryOnlyModule
- PanicModule

`AimAssistModule` предназначен для легитной видимой доводки; `Aim Height` находится только в нём. `PacketLoggerModule` снят с публичной регистрации ClickGUI; его RAM-only трассировщик остаётся внутренним диагностическим классом. Исторические combat identifiers остаются совместимыми алиасами `KillAuraModule`.

## Dot-команды

Командный префикс — точка. Зарегистрированные команды (18):
- `.panic`, `.unload` — включить Panic.
- `.cfg` / `.config` — профили: save, load, delete, list, info, preset, dir, reset.
- `.search` — add, remove, list, clear, reset.
- `.help` — список команд или справка по выбранной команде.
- `.toggle` — переключить модуль.
- `.friend` — add, remove, list, clear.
- `.staff` — add, remove, list, clear.
- `.verify` — статус проверки подлинности сборки.
- `.lang` — ru, en, next.
- `.theme` — выбрать тему, next, list.
- `.hudscale` — масштаб HUD-виджета.
- `.spec` — наблюдение за загруженным игроком, off.
- `.gps` — add, remove, set, off, list.
- `.macros` — add, remove, list, clear.
- `.bind` — назначение, просмотр и очистка биндов.
- `.itembind` — режимы ServerItems, автоматизация и бинды предметов.
- `.set` — изменить настройку модуля.
- `.neuro` (`.neural`) — create, train, list, info, delete, active для RAM-профилей нейроротации KillAura.

## Горячие клавиши
- **Right Shift** — ClickGUI.
- **F12** — Panic; клавиша восстановления настраивается в Panic.
- HUD Editor открывается из ClickGUI.

## Build baseline

Minecraft 1.21.4, Fabric Loader 0.20.1, Fabric API 0.119.4+1.21.4, JDK 21, Gradle Wrapper 8.14.9, Fabric Loom 1.12.7.

```bash
./gradlew --no-daemon --stacktrace clean build releaseArtifact
```

GitHub Actions workflow **Build and verify** builds and validates the remapped production JAR.
