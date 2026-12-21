# AniLiberty (ex AniLibria)

> **Неофициальный форк.** Не связан с командой AniLiberty. Оригинал: [anilibria/anilibria-app](https://github.com/anilibria/anilibria-app); ссылки на RuStore ниже ведут на официальные сборки.
>
> Отличия от оригинала: свой `applicationId` (`com.m4isper.aniliberty`, `.lite`, `.tv`), имя «AniLiberty Unofficial», своя иконка, удалены аналитика (AppMetrica), реклама (Yandex Mobile Ads) и пуши на Firebase. Уведомления о новых сериях в избранном — локальные, через WorkManager, без сервера и Google Play Services. DI переведён с Toothpick/quill-di на Koin 4.2 (модули `dataModule`, `appModule`, `viewModelModule`, параметры ViewModel через `parametersOf`). UI постепенно переезжает на Compose: пилот — экран команд (`TeamsScreen`, `AppComposeTheme`, `ComposeView` во фрагменте).
>
> Код распространяется под GPL v3, права на название и логотип принадлежат авторам оригинала. Ветки: `4isper/dev` — разработка, `4isper/stable` — стабильная линия, `develop`/`master` — зеркала апстрима.
>
> Версии форка: mobile `2.14.2-fork.1` (versionCode `7301`), tv `1.3.2-fork.1` (`801`). Канал обновлений и резервная конфигурация — `check.json`, `check-tv.json` и `config.json` в ветке `4isper/dev` этого репозитория. При бампе версии поднимайте `versionCode` в `gradle/libs.versions.toml` и `version_code` в `check*.json` синхронно — это проверяет тест `ForkUpdateFilesTest`.

> **Источники и офлайн-просмотр.** Кроме плеера AniLiberty добавлен источник Kodik: вкладка «Kodik» в нижней панели (каталог и поиск по тайтлам, экран тайтла со всеми озвучками и сериями), а на странице релиза — дополнительные вкладки с другими озвучками, подобранными по названию и году. Серии Kodik воспроизводятся в нативном плеере приложения: embed-ссылка Kodik резолвится в прямые HLS-потоки (через endpoint плеера `/ftor`), работает переключение качества 480p/720p/1080p (если доступно). При запуске серии Kodik плеер собирает весь плейлист выбранной озвучки (шит «Плейлист», переключение серий, автопереход по окончании как у AniLibria) и запоминает позицию просмотра Kodik-серий отдельно от истории AniLiberty — можно продолжить с места. По умолчанию используется встроенный публичный токен из списка [YaNesyTortiK/AnimeParsers](https://github.com/YaNesyTortiK/AnimeParsers/blob/main/kdk_tokns/TOKENS.md); если Kodik перестанет его принимать, приложение само подтянет обновлённый `tokens.json` оттуда, расшифрует токены, проверит их и сохранит рабочий. Свой токен можно указать в «Настройки → Источник Kodik» или задать на сборке (`kodikToken=...` в `local.properties` / `-PkodikToken=...`). Метаданные тайтлов Kodik дополняются из Shikimori API по `shikimori_id` (постер, описание, жанры, рейтинг) с фолбэком на данные Kodik. Серии AniLiberty можно скачивать в приложении (HLS 480p/720p/1080p) и смотреть офлайн: «Ещё → Загрузки» или кнопка загрузки у серии на странице релиза. Серии Kodik (на вкладках Kodik страницы релиза и на экране тайтла в каталоге Kodik) тоже скачиваются офлайн — с выбором реально доступного качества потока; подписанные ссылки Kodik перерезолвятся перед загрузкой/повтором, а скачанное играет в нативном плеере без сети. В «Настройки → Загрузки → Качество загрузок» можно выбрать «Спрашивать каждый раз» (по умолчанию), «480p», «720p» или «1080p» — тогда скачивание стартует сразу в ближайшем доступном качестве без шита выбора (и для AniLibria, и для Kodik). Прогресс виден в строке серии (кольцо с процентом), сводным индикатором в шапке экрана релиза/Kodik/«Загрузок» (процент, скорость, ETA) и в уведомлении foreground-сервиса (загрузка продолжается при свёрнутом приложении). Загрузки можно ставить на паузу и продолжать с места остановки — уже скачанные сегменты не перекачиваются, при ошибке сети прогресс сохраняется и «Повторить» докачивает начатое. Прерванные завершением процесса загрузки продолжаются автоматически при старте приложения, сетевые ошибки повторяются с backoff и возобновляются при появлении сети. В уведомлении доступны действия «Пауза»/«Отмена», а для приостановленных — отдельное уведомление с «Продолжить»/«Отменить»; в «Загрузках» есть «Пауза всех»/«Продолжить всех». При старте проверяется целостность скачанных серий и удаляются осиротевшие папки; число одновременных загрузок (1–3) настраивается в «Настройки → Загрузки → Одновременно загрузок».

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
