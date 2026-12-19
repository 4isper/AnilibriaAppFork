# AniLiberty (ex AniLibria)

> **Неофициальный форк.** Не связан с командой AniLiberty. Оригинал: [anilibria/anilibria-app](https://github.com/anilibria/anilibria-app); ссылки на RuStore ниже ведут на официальные сборки.
>
> Отличия от оригинала: свой `applicationId` (`com.m4isper.aniliberty`, `.lite`, `.tv`), имя «AniLiberty Unofficial», своя иконка, удалены аналитика (AppMetrica), реклама (Yandex Mobile Ads) и пуши на Firebase. Уведомления о новых сериях в избранном — локальные, через WorkManager, без сервера и Google Play Services. DI переведён с Toothpick/quill-di на Koin 4.2 (модули `dataModule`, `appModule`, `viewModelModule`, параметры ViewModel через `parametersOf`). UI постепенно переезжает на Compose: пилот — экран команд (`TeamsScreen`, `AppComposeTheme`, `ComposeView` во фрагменте).
>
> Код распространяется под GPL v3, права на название и логотип принадлежат авторам оригинала. Ветки: `4isper/dev` — разработка, `4isper/stable` — стабильная линия, `develop`/`master` — зеркала апстрима.
>
> Версии форка: mobile `2.14.2-fork.1` (versionCode `7301`), tv `1.3.2-fork.1` (`801`). Канал обновлений и резервная конфигурация — `check.json`, `check-tv.json` и `config.json` в ветке `4isper/dev` этого репозитория. При бампе версии поднимайте `versionCode` в `gradle/libs.versions.toml` и `version_code` в `check*.json` синхронно — это проверяет тест `ForkUpdateFilesTest`.

Клиент для [aniliberty.top](https://aniliberty.top/)

Мобильное приложение: [RuStore](https://www.rustore.ru/catalog/app/ru.radiationx.anilibria.app) | [Releases](https://github.com/anilibria/anilibria-app/releases?q=version)

Android TV приложение: [RuStore](https://www.rustore.ru/catalog/app/ru.radiationx.anilibria.app.tv) | [Releases](https://github.com/anilibria/anilibria-app/releases?q=tv)

## Сборка для разработки

Debug-сборка не требует приватных ключей подписи:

```shell
./gradlew :media-mobile:assembleDebug :app-mobile:assembleDebug :app-tv:assembleDebug
```

# Лицензия #
Исходный код распостраняется под лицензией GPL v3

> Copyright (C) 2017-2024  Evgeniy Nizamiev [(radiationx@yandex.ru)](mailto:radiationx@yandex.ru)
> 
> This program is free software; you can redistribute it and/or modify
> it under the terms of the GNU General Public License as published by
> the Free Software Foundation; either version 3 of the License.
