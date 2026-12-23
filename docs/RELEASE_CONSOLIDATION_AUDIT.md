# Release consolidation — Stage 1 audit checkpoint

Дата аудита: 2026-12-23. База: main `5a620f62227dde70b3f0d54862c6cba4ab02018277cb1d907d0ed9e8d84e1373`.

## Результат по доступным веткам

Сравнение выполнено относительно указанного main. `ahead_by` — число уникальных коммитов ветки относительно базы; `behind_by` — число коммитов базы, отсутствующих в ветке.

| Ветка | Ahead / behind | Изменения относительно main | Решение |
|---|---:|---|---|
| `feat/stage-11-final-audit` | 3 / 3 | README, новый docs/MODULES_OVERVIEW.md, комментарий в ClientStorage | Полезная документация перенесена и адаптирована. Изменение ClientStorage только уточняет уже существующий read-only startup; поведение main эквивалентно, повторный перенос не нужен. |
| `feat/stage-8b-recon-qol` | 0 / 31 | Нет уникальных файлов в сравнении | Полностью позади main; Stage 8B уже вошёл через PR #15. |
| `stage-5-network-combat-neural` | 0 / 77 | Нет уникальных файлов в сравнении | Полностью позади main; Stage 5 уже вошёл через PR #6. |
| `refactor/stage-1-cleanup` | 10 / 80 | Старый build/README, удаление Category/ConfigProfiles/Theme, старых mixins и NoRender | Историческая ветка до актуальной архитектуры. Не cherry-pick: main содержит итоговые изменения и более поздние фиксы. |
| `refactor/stage-1-skeleton` | 13 / 80 | Старый skeleton, другой mod id/package/resource namespace, старые build-файлы | Не переносить: несовместимая исходная основа, целевой код уже заменён и развит в main. |
| `main` | 0 / 0 | База | Источник истины. |
| `release/final-consolidation` | 0 / 0 до checkpoint-коммитов | Создана от точного SHA базы | Рабочая ветка этапа консолидации. |

## PR и история

- Найдены PR #1–#22: #1 и #2 закрыты без merge; #3–#21 закрыты и merged; #22 — текущий Draft PR.
- PR #3–#21 охватывают Stage 2–10, stack refresh, architecture rework и global audit. Их функциональность уже представлена в текущем main; повторное применение создаст дубли/конфликты.
- Stage 8B и Stage 5 legacy refs не содержат уникальных коммитов относительно текущего main.
- Branch search вернул 7 веток; продолжение страницы поиска пустое. Ветка release/final-consolidation создана в рамках этого этапа.
- GitHub commit search вернул последние 100 коммитов в истории, но не предоставляет полный список недостижимых объектов Git. Поэтому нельзя подтвердить отсутствие физически недостижимых dangling commits только через доступные branch/PR/search API. Все доступные refs и PR проверены; скрытые/удалённые refs не могут быть восстановлены по одному поиску коммитов.

## Переносы в release/final-consolidation

1. README синхронизирован с актуальными зависимостями main: Minecraft 1.21.4, Loader 0.20.1, Fabric API 0.119.4+1.21.4, Java 21, Gradle 8.14.9, Loom 1.12.7.
2. Добавлен docs/MODULES_OVERVIEW.md по актуальному ClientBootstrap. Подсчёт текущего исходника: 62 регистрации (HUD 6, Combat 8, Movement 12, Player 13, Render 16, Misc 7).
3. Обновлены команды, архитектурные точки входа, RAM-first / MemoryOnly и описание Panic.

## Проверенные факты текущего main

- ClientBootstrap централизует регистрацию модулей, команд и render layers.
- ModuleManager использует типизированный Registry<Module>; ClientEventBus централизует клиентские события.
- necrozd.mixins.json содержит 29 записей mixin.
- Stage 10 имеет отдельную документацию docs/STAGE_10.md.
- Build workflow публикует remapped production JAR через releaseArtifact и releaseChecksums.

## Ограничения

Сравнение Git refs и PR metadata не доказывает runtime-совместимость сторонних модов и не заменяет in-game тесты. Старые ветки не переписывались и не удалялись. В этом этапе перенесены только изменения, которые можно подтвердить как полезные и совместимые с текущим main.
