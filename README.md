# AniLiberty (ex AniLibria)

> **Неофициальный форк.** Не связан с командой AniLiberty. Оригинал: [anilibria/anilibria-app](https://github.com/anilibria/anilibria-app); ссылки на RuStore ниже ведут на официальные сборки.
>
> Отличия от оригинала: свой `applicationId` (`com.m4isper.aniliberty`, `.lite`, `.tv`), имя «AniLiberty Unofficial», своя иконка, удалены аналитика (AppMetrica) и реклама (Yandex Mobile Ads), Firebase отключён (пуши не работают без собственного `google-services.json`).
>
> Код распространяется под GPL v3, права на название и логотип принадлежат авторам оригинала. Ветки: `4isper/dev` — разработка, `4isper/stable` — стабильная линия, `develop`/`master` — зеркала апстрима.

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
