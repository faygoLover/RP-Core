# RP Core — что менялось

## 0.17.12 (09.12.2026) — коробки скелета совпадают с моделью игрока

Без изменения API. Позы задаются углами и креплениями модели (`hitbox/ModelPose`, как `HumanoidModel.setupAnim`): присед,
сидя, ползком, с оружием. Эмоции Emotecraft (и `/sit`, `/lay` с анимацией) считает проигрыватель player-animation-lib
(`EmotePoseReader`). История поз тел — по списку `SkeletonHistory.BODIES` (вход и выход сущности из мира), без перебора
всех сущностей каждый тик. Тест в `CoreBricksTests`.

## 0.17.11 (09.12.2026) — анатомический скелет 11 коробок и история поз

Только добавления. Пакет `api.hitbox` (`RpHitboxes`, `BodySkeleton`, `SkeletonBox`, `Obb`, `BoxHit`, `PoseKind`,
`LyingPose`) и внутренняя часть `hitbox` (`SkeletonPoses`, `SkeletonHistory`, `EmotePoseReader`): 11 ориентированных
коробок тела (сгибы в локтях, коленях и пояснице, позы стоя/присед/сидя/ползком/с оружием/лёжа на спине/эмоции
Emotecraft через `ServerEmoteAPI`, секундный буфер истории под пинг стрелка). В `BodyProvider` — методы по умолчанию
`skeletonHandles`, `skeletonActiveBoxes`, `skeletonLyingPose`, `skeletonWeaponStance`. Тест `CoreBricksTests.skeletonHitboxes`.

## 0.17.10 (08.12.2026) — труп в мешок, недоступное в HUD

Только добавления. Розетка `BaggableBody` — пустой труп чужого мода, который мод тела подбирает в мешок для трупов.
`HudElement.available(player)` (по умолчанию true) — недоступный игроку элемент не рисуется и не показывается в редакторе `/rphud`.

## 0.17.9 (07.12.2026) — осмотр чужого трупа

Только добавления. `api.ExaminableBody` — труп чужого мода, который мод тела осматривает как своё тело, и
`BodyProvider.corpseSnapshot` — снимок тела в момент смерти. Реализуют RP Boss и RP Medicine.

## 0.17.4 (05.12.2026) — боль без раны и чужие мысли

Только добавления. `BodyProvider.painSpike` и обёртка `RpCoreAPI.painSpike` — вспышка боли без раны (реализует
RP Medicine). `MindProvider.thought` и `RpCoreAPI.thought` — мысль внутренним голосом мода психики (реализует
RP Psyche). Обёртка `RpCoreAPI.sensation` для `BodyProvider.sensation`. Первый потребитель — RP Paranormal (вызов
«Дланей» поначалу болит и пугает).

## 0.17.3 (05.12.2026) — внешняя вкладка окна перков

Только добавление. `api.client.PerkWindowTabs` (клиент): мод регистрирует вкладку (подпись, когда видна, экран),
окно персонажа RP Perks рисует её кнопку рядом со своими вкладками и открывает экран мода. Первый потребитель —
RP Paranormal («Параспособности»).

## 0.16.0 (24.11.2026) — розетки для Веса 2.0

Только добавления: подписи не менялись, все моды семейства собираются против этой версии без правок.

- `NutritionProvider.energyBalance`, `muscleRealization` (по умолчанию 0 и 1) и обёртки `RpCoreAPI.energyBalance`,
  `muscleRealization` — баланс энергии и множитель действующих Силы и Телосложения от потери мышц (мод питания).
- `TraitProvider.skillValue` (дробный действующий уровень), `skillBase` (наработанный без временных поправок), по
  умолчанию — `skill`; обёртки `RpCoreAPI.skillValue` (`OptionalDouble`), `skillBase` (`OptionalInt`). `/rpcore skill`
  показывает действующий уровень дробным, если он временно снижен.
- `BodyNorms.state(…, previous, fatMargin, bmiMargin)` — состояние тела с гистерезисом. `RpCoreAPI.bodyState` на сервере
  теперь помнит прошлое состояние игрока (раздел `rpcore_body`) и меняет его, только когда граница пройдена с запасом;
  запас — раздел `body` в `rpcore-common.toml` (`hysteresis_fat_pp` 1,0, `hysteresis_bmi` 0,3).
- Событие `PatientExaminedEvent(examiner, patient)` — медик осмотрел пациента.
- Тест `CoreBricksTests.bodyHysteresis`, проверки новых ответов по умолчанию.

## 0.15.0 (16.11.2026) — общие механизмы для модов семейства

Только добавления: прежний API не менялся, старые jar модов работают с этой версией.

- `api/data/PlayerStore`, `api/data/PersistentTag` — данные игрока с общим жизненным циклом (сохранение, смерть,
  возврат из Края, отправка клиенту, выход).
- `api/config/SettingsBinder` — привязка полей класса настроек к конфигу.
- `api/Worn` — надетое в слотах Curios (Curios необязателен).
- `RpCoreAPI.BODY_REFERENCE`, `RpCoreAPI.bodyRate()` — один эталон времени тела.
- `api/data/Matcher` — список id и тегов из датапака.
- Розетки: `BodyProvider.down/withdrawal/craving/formerAddiction/antipsychotic/infect`, `MindProvider`
  (`RpCoreAPI.registerMind`, `stressImpulse`, `sanityHit`), `TraitProvider.teach`
  (`RpCoreAPI.grantKnowledge`), `RpCoreAPI.grantAdvancement`.
- `api/LightProvider` (`RpCoreAPI.registerLight`, `carriesLight`) — «несёт включённый свет».
- `RpCoreAPI.reportCompat`, `compat()`, команда `/rpcore compat` — отчёт о необязательных интеграциях модов семейства.
- `Worn.find` — первый надетый предмет без создания списков.
