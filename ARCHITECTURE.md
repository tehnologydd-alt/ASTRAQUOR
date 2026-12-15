# Архитектура
- Kotlin: MainActivity связывает LibGDX и нативные Android Views.
- render/SpaceScene: GL-сцена и временные изображения.
- model/Catalog, GameState: каталог рас, классов, модулей и локальное тестовое состояние.
- ui/Theme, Hud, Screens: отдельные компоненты HUD и экранов.
- assets/art: только изображения концептов из Varyag, не код и не финальные модели.
- В будущем отдельные пакеты flight, combat, mining, world, audio, ships/faction1..4.
- Никаких inline base64, HTML, WebView. Читаем узкие файлы и только ошибки CI.
- Баланс тестовый. Android applicationId com.astraquor.game, старый Varyag не изменяем.
