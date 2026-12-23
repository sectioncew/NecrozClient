# NecrozClient

**Necrozd** — клиентский мод для **Minecraft 1.21.4**, построенный на **Fabric** и **Java 21**.

| Свойство | Значение |
|---|---|
| Minecraft | 1.21.4 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.119.4+1.21.4 |
| Java | 21 |
| Gradle Wrapper | 8.14.9 |
| Fabric Loom | 1.12.7 |
| Mod ID | `necrozd` |
| Package | `com.necrozd.client` |

Проект ориентирован на multiplayer: логика работает с клиентом и синхронизированным состоянием мира/сервера, без зависимости от интегрированного сервера.

## Возможности

- Bento / Crimson Spider Lily ClickGUI, Splash и Title Screen, HUD и HUD Editor.
- Combat: единый KillAura, Criticals, MaceSwap, TargetStrafe, WindMaceCombo, фильтрация целей и синхронизация ротаций.
- Movement / Player: SafeWalk, ElytraBoost, Freecam, автоматизация инвентаря, ServerItems и защита от конфликтующих действий.
- Render: ESP, StorageESP, Wallhack, Trajectories, Tracers, Trails, JumpCircles и HUD-виджеты.
- ClientStorage в `gameDir/necrozd/`, RAM-first обработка и атомарная запись через SafeFiles.
- Panic: **F12**, `.panic` или `.unload`; отключение модулей, очистка временного состояния и блокировка биндов до восстановления.

Полный перечень зарегистрированных модулей и команд: [docs/MODULES_OVERVIEW.md](docs/MODULES_OVERVIEW.md). Архитектура боевой системы: [docs/STAGE_10.md](docs/STAGE_10.md).

## Команды

- `.search` — управление списком блоков для поиска.
- `.config` / `.cfg` — управление конфигурационными профилями.
- `.bind` и `.toggle` — бинды и переключение модулей.
- `.gps` — управление GPS-точками.
- `.friend`, `.staff`, `.spec`, `.macros` — социальные и клиентские утилиты.
- `.itembind` — режимы и действия ServerItems.
- `.set`, `.neural`, `.lang`, `.theme`, `.verify` — настройки, combat-профиль, язык, тема и проверка целостности.
- `.panic` / `.unload` — Panic; `.help` — справка.

**Клавиши:** Right Shift — ClickGUI; F12 — Panic (клавиша восстановления настраивается).

## MemoryOnly и хранение

MemoryOnly запрещает файловые записи через SafeFiles и удерживает изменения конфигурации/профилей в оперативной памяти. После выключения режима накопленные данные могут быть сохранены атомарно. Это не удаляет уже существующие файлы и не гарантирует очистку памяти процесса.

Tick/render hot-path не должен выполнять файловый ввод-вывод. Постоянные записи выполняются вне горячих циклов через SafeFiles.

## Сборка

Требуется JDK 21. Используется Gradle Wrapper 8.14.9 и Fabric Loom 1.12.7.

```bash
./gradlew --no-daemon clean build
```

GitHub Actions **Build and verify** проверяет сборку и remapped production JAR, а также публикует release artifact и checksum.

## Установка

1. Установите Minecraft 1.21.4 и Fabric Loader 0.20.1.
2. Добавьте Fabric API 0.119.4+1.21.4.
3. Поместите JAR NecrozClient в каталог `mods/`.
4. Запустите Fabric-профиль.

## Проект

- Mod ID: `necrozd`
- Java package: `com.necrozd.client`
- Client data: `gameDir/necrozd/`
- Composition root: `ClientBootstrap`
- Регистрация: типизированные `Registry<T>` и `ClientEventBus`

См. [CHANGELOG.md](CHANGELOG.md), [SCOPE.md](SCOPE.md) и [SECURITY.md](SECURITY.md).
