# ASTRAQUOR — утверждённый дизайн интерфейса

Постоянный визуальный стандарт, согласованный игроком 17 декабря 2026 года. Не менять стилистику без прямого согласования.

- Альбомная ориентация Android; графитовые поверхности, оранжевые неоновые фаски и активные кнопки, белый текст, сдержанные тёмные фоны. Цвета щитов, энергии, опасности и рас имеют собственную семантику.
- Титульный экран: крупный логотип, космическая иллюстрация, пять рабочих действий (новая игра, продолжение, загрузка ручного сохранения, изолированный полигон, настройки).
- Командный центр: компактная левая навигация, корабль и живые показатели в центре, рекомендации бортового ИИ справа, нижняя панель быстрых переходов.
- Магазин: категории слева, компактные карточки в сетке, фильтры, описание и действия выбранного товара справа, сравнение с установленным модулем. Не смешивать все товары в одной длинной полосе.
- Вторичные экраны используют тот же Theme и NeonPlate, избегают пустых полноширинных заголовков. Не менять 3D-корабли и боевую механику при косметических правках.
- Макеты являются визуальной целью, а не статичными картинками, заменяющими рабочие элементы. Никаких фиктивных балансов, уровней и несуществующих товаров. Окончательное совпадение проверять на реальном телефоне.

## Исправление по скриншотам v0.1.92
Оранжевый — только световые фаски, акценты и активная кнопка, не коричневый фон. Статистика и навигация закреплены; прокручиваются только длинные таблицы/списки. В ангаре, вооружении и модулях рабочая зона занимает остаток высоты. На компактных экранах высоты и поля уменьшаются, текст остаётся читаемым. Фактический трюм 30 000 м³ / 15 000 т, никакие иллюстративные числа макета не переносить в механику.

Вторичные страницы оборудования используют общий браузер (список моделей слева, одна выбранная модель справа); производственные цели и задачи ИИ показываются одновременно. Системные PopupMenu не использовать в HUD. Оформление окон — непрозрачный графит с оранжевой окантовкой.

## HUD v0.1.95
Утверждённый макет управления: верхние показатели, компактный правый блок навигации и режимов, индикатор угла 15–55° слева, левый стик курса/тангажа с тягой и креном, правый независимый стик обзора и сброс, центральная панель боя из семи действий. Свободная орбита 360°, плавный переход через границу угла; стандартный задний, свободный и приближённый боевой режимы плюс прежний мостик. Сохранять семантические цвета. Вёрстка адаптируется к экрану; реальное визуальное сравнение необходимо.

HUD revision .96: reference proportions, a centered brand/compass, separate rounded stick rings overlapping inset control panels, centered equal combat cells with all eight silo indicators, dark glass with localized bright orange edges, green active auto button. Keep ship fully above controls through adjusted external framing; do not change ship mesh or physics. Neutral navigation contacts are not threats.

## HUD v0.1.97
Один круглый стик курса/тангажа слева; справа только вертикальная тяга и крен (тяга -100…+100%, крен — команда угловой скорости двигателя с возвратом к нулю). Камера: верхнее меню, сброс, свайп по космосу 360°, 15–55°. Верхняя левая панель под меню: Цель, Задания, Маршрут, Переход. Центральная боевая панель и корабль неизменны.

## HUD v0.1.98
Четыре постоянные узкие вертикальные закладки на левом краю (Цель, Задания, Маршрут, Переход); отдельная вертикальная закладка Сканер на правом краю. Панели выезжают внутрь экрана, повторный тап или тап по свободному пространству закрывает их. Указатель цели: слева скорость в м/с, справа тангаж/крен в градусах, над числами по одной оранжевой линии, без нижних линий и подписей. Сканер использует существующую карту и реальные данные, будущие режимы не имитируются. Нижнее управление и камера неизменны.

HUD v0.1.99: left edge labels read top to bottom; scanner reads bottom to top. Reticle rules shortened, inner tips slope downward, smaller numeric telemetry close to center. Throttle and roll retain existing input behavior with detailed graduated orange scales, actual dynamic rate limits, intermediate labels and inner bevels.

Scanner v0.1.100: sector-centered and ship-centered survey, zoom +/- and auto range, overlapping labels suppressed, candidate selection from actual plotted contacts or list, explicit route/clear using SectorSurvey. No autopilot, no fictitious signals. Preserve HUD.

Resource autopilot: selected deposit only, no teleport or automatic mining. Standoff safetyRadius+500m; speed bounded by engine profile and remaining distance. Stop on detected path obstruction; no automatic detour yet. Manual inputs cancel. On save/load do not resume autopilot automatically.

Cruise v0.1.103: automatic optional acceleration for clear local autopilot routes >=8 km before standoff. Maximum x8 normal forward, x12 acceleration, x6 braking; ordinary approach resumes within 2.5 km. No teleportation. Respect collision guard and energy reserve. Visual speed streaks behind the scene and brighter/longer exhaust fade smoothly. Interstellar transit is a later independent mode.

Mining: 4 installed starter drones, 10 t cargo each, automatic priority by production deficit, no extraction outside safe zone. Actual flight paths from side bays and back. Ore removed only at successful delivery; cancelled or interrupted sorties do not create cargo. Carrier waits for return before moving. Drone and production inventory are separate until manufacturing is implemented.

Scanner fixed landscape workspace: icon rail, map left, selected actual mineral contact right, compact controls and scroll confined to ore list. Gold color means production priority, not a gold resource. Mining HUD shows real four drone phases/progress. Smooth asteroid mesh and procedural mineral albedo; blue exhaust and drilling sparks cosmetic, ship geometry unchanged.

Asteroid v0.1.106: independent asymmetric fracture shapes, large planes and concave recesses, finer ridges, close/far mesh LOD. 1024x512 diffuse and specular maps shared per mineral (depleted neutral), with baked relief, dark fracture seams and concentrated mineral veins. Collision sphere and mining state remain unchanged. Not a photographic or PBR asset; artistic tuning on device required.

Asteroids v0.1.107: approved matte finish; weak localized specular only in concentrated mineral patches, reduced baked highlight contrast, no shine on depleted rock. Preserve silhouette, UVs, ore palette, texture resolution and collision geometry.

Item artwork integration: MaterialGlyph uses cached offline PNG from art/items/<lowercase CargoItem.name>.png in cargo, warehouse, inventory, market, scanner and production. Existing vector fallback remains if an asset is absent. No catalogue/economy changes. 21 approved PNGs bundled in app/src/main/assets/art/items; five products await model-consistent art.
