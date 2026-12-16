# OcsiGram — задание для Copilot

## 0. Как работать с этим файлом

- Прочитай файл целиком до начала работы.
- Выполняй ТОЛЬКО тот этап (раздел 11), который назван в задании. Остальные не трогай и не «заготавливай наперёд».
- После этапа остановись и выведи отчёт (раздел 12).
- Если что-то неясно — не придумывай: выбери самый простой и безопасный вариант и задай вопрос в отчёте.

## 1. Главные принципы: просто и надёжно

OcsiGram — собственный клиент Telegram для Android (Kotlin, Jetpack Compose, TDLib, Material 3 Expressive). Приоритеты: простота, надёжность, скорость, правильная обработка ошибок. Владелец не программист, поэтому код должен быть понятным.

1. Один Gradle-модуль `app`. Новые Gradle-модули НЕ создавать.
2. Только библиотеки из раздела 5. Новую библиотеку добавляй, только если без неё нельзя, и объясни зачем в отчёте.
3. Никаких абстракций «на будущее». Интерфейс или базовый класс — только если уже есть два реальных варианта.
4. Один файл — одна задача, не длиннее примерно 300 строк, понятные имена. Комментарии короткие, по-русски, объясняют «зачем», а не «что».
5. Экран (composable) получает только состояние и лямбды-события. ViewModel — отдельно. Так работают `@Preview`. Внешний вид живёт только в `ui/design/`, экраны лишь собирают из него интерфейс.
6. Зависимости идут в одну сторону: `ui → data → tdlib`. Обратных зависимостей нет.
7. Плагины в будущем возможны, но сейчас их НЕ делаем и ничего под них не готовим (раздел 13).

## 2. Ограничения среды (читать внимательно)

1. Код редактируется в GitHub Codespaces. Приложение там НЕ собирается и НЕ запускается. Сборку и запуск делает владелец в Android Studio.
2. НЕ создавай и НЕ изменяй workflow GitHub Actions. НЕ добавляй CI-сборку приложения.
3. НЕ запускай `./gradlew assemble*` и `./gradlew test`, не пытайся ставить Android SDK в Codespaces.
4. Нативные библиотеки TDLib (`libtdjni.so`) и Java-классы TDLib (`Client`, `TdApi`) подготовлены владельцем. Не пересобирай, не заменяй, не добавляй бинарные файлы в репозиторий.
5. Так как код нельзя проверить компиляцией, пиши консервативно:
   - используй только API, которые реально есть в выбранных версиях библиотек, не выдумывай методы (сверяйся с документацией, раздел 14);
   - все зависимости — в `gradle/libs.versions.toml`, с явными версиями, последние стабильные и совместимые друг с другом (смотри release notes);
   - импорты полные, без `*`.
6. Каркас проекта уже существует. Сначала изучи репозиторий (модули, пакеты, build-типы, `config/`, `.gitignore`). Расширяй существующее, не пересоздавай проект, не переименовывай базовый пакет `org.ocsigram.lite`. Если в каркасе уже несколько Gradle-модулей — ничего не удаляй и не переноси, новых не добавляй, а в отчёте этапа 1 коротко предложи, как свести всё в `app`.
7. `google-services.json` и keystore УЖЕ есть у владельца. Не создавай их заново, не подставляй выдуманные значения, не печатай и не коммить пароли, алиасы и пути к ключам.
8. `api_id` и `api_hash` — только из существующего конфиг-файла с заглушками (`config/tdlib.properties`, если он есть). Не хардкодь и не коммить реальные значения.
9. Приложение везде называется OcsiGram. Строки интерфейса — в `strings.xml`.

## 3. Конфигурация сборки

**Пакеты**

- `namespace` и пакет кода: `org.ocsigram.lite`.
- Release: `applicationId = "org.ocsigram.lite"`.
- Debug (она же бета): `applicationIdSuffix = ".beta"` → `org.ocsigram.lite.beta`. Плюс `versionNameSuffix = "-beta"` и другое имя приложения («OcsiGram Beta»). Обе сборки должны ставиться на устройство одновременно.

**SDK**

- `minSdk = 34` (Android 14+).
- `compileSdk` — API 37 с minor-версией 1, который требуется Compose из BOM; Gradle 9.6.0 — минимум для AGP 9.5.
- `targetSdk = 36`.
- JDK 17 или 21.

**ABI**

Ровно два, во ВСЕХ build-типах (release тоже проверяется на эмуляторе):

```kotlin
defaultConfig {
    ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
}
```

- `arm64-v8a` — практически все телефоны с Android 14+. `x86_64` — эмулятор Android Studio.
- `armeabi-v7a` и `x86` не добавлять.
- Для каждого ABI нужна своя `libtdjni.so` (по существующей схеме в проекте). Если для какого-то ABI её нет — добавь в Gradle понятное предупреждение с названием ABI (без падения Sync) и упомяни это в отчёте. Заглушки-бинарники не добавлять.
- Справка владельцу: на эмуляторах и устройствах Android 15+ со страницей памяти 16 КБ `libtdjni.so` должна быть собрана с выравниванием 16 КБ (NDK r28+ делает это по умолчанию).

**Подпись**

- Release подписывается существующим keystore через существующий конфиг в `config/` (посмотри, как это уже устроено, новую схему не придумывай).
- Если файла с параметрами подписи нет на машине (например, в Codespaces), Gradle Sync не должен падать.
- Debug — стандартный debug-ключ.

`versionCode` и `versionName` — в одном месте.

## 4. Структура проекта (один модуль `app`)

```
org.ocsigram.lite
├── OcsiApp.kt          Application: создаёт AppContainer
├── MainActivity.kt     единственная Activity
├── AppContainer.kt     простой класс, который хранит единственные экземпляры:
│                       TdClient, репозитории, Analytics, AppSettings
├── navigation/         маршруты и NavHost
├── tdlib/              ВСЁ, что связано с TDLib: TdClient, AuthState, ConnectionState, маппинг ошибок
├── data/               репозитории (чаты, сообщения, файлы) и простые модели для экранов
├── ui/
│   ├── design/         ВЕСЬ внешний вид: тема, цвета, шрифты, формы, отступы,
│   │                   оформленные элементы (кнопки, поля, карточки, аватар, плашки) и их превью
│   ├── auth/           экран входа + ViewModel
│   ├── chatlist/       список чатов + ViewModel
│   ├── chat/           экран чата + ViewModel
│   └── settings/       настройки + ViewModel
├── analytics/          Analytics: единственное место, где используется Firebase
├── settings/           AppSettings (DataStore)
└── common/             AppError, Outcome, AppLogger
```

Правила:

- Типы TDLib (`TdApi`, `Client`) видны только в `tdlib/` и `data/`. В `ui/` их быть не должно.
- Типы Firebase видны только в `analytics/`.
- Папка `ui/design/` отвечает только за ВНЕШНИЙ ВИД и ничего не знает про TDLib, данные и ViewModel. Экраны (`ui/auth/`, `ui/chatlist/` и т.д.) отвечают за то, ЧТО на экране (какие поля, кнопки, списки), и собирают его только из элементов `ui/design/`.
- В экранах нельзя задавать цвета, размеры шрифта, скругления и отступы числами или через `Color(...)`. Всё берётся из `ui/design/`. Чтобы поменять внешний вид, правят только `ui/design/`, экраны не трогают.
- В `ui/design/` лежит: тема (цвета, типографика, формы), отступы и размеры, оформленные элементы (кнопка, поле ввода, карточка, строка списка, аватар, плашка ошибки, баннер соединения) — они принимают только текст, состояние и лямбды, — и файл-галерея с `@Preview`, где все элементы показаны в разных состояниях (обычное, выключенное, ошибка) в светлой и тёмной теме. Так дизайн проверяется в Android Studio без запуска приложения и без TDLib.
- DI-библиотек (Hilt, Koin и т.п.) НЕ добавлять. Единственные экземпляры создаёт `AppContainer`, ViewModel создаются через `viewModelFactory { initializer { ... } }`. Если в каркасе уже есть DI — оставь как есть, не меняй.

## 5. Библиотеки

Только эти:

| Что | Чем |
|---|---|
| Язык / UI | Kotlin, Jetpack Compose (BOM), Material 3 с Expressive: `MaterialExpressiveTheme`, `MotionScheme.expressive()`, динамический цвет, волнистые индикаторы, `FilledTonalButton`. API помечены `@ExperimentalMaterial3ExpressiveApi` — используй `@OptIn` точечно |
| Асинхронность | Coroutines + Flow |
| Навигация | Navigation Compose, простые строковые маршруты |
| Настройки | DataStore |
| Картинки | Coil 3: файл, скачанный TDLib, показывается через `AsyncImage` по локальному пути (без собственных загрузчиков) |
| Аналитика | Firebase Analytics (Firebase BoM + плагин `com.google.gms.google-services`) |
| Тесты | JUnit — только для маппинга ошибок |

НЕ добавлять: Hilt/Koin, Room (у TDLib своя база), Paging 3 (у TDLib своя подгрузка), LeakCanary (ни иконки, ни пункта «Leaks» в сборках), Crashlytics, Cloud Messaging и другие сервисы Firebase, дополнительные Gradle-модули.

## 6. TDLib (`tdlib/`)

Один класс `TdClient`, один экземпляр на процесс (в `AppContainer`). Он НЕ закрывается при уничтожении Activity — только при явном выходе из аккаунта.

- Обработчик апдейтов быстрый и неблокирующий: складывает апдейты в `Channel`, а отдельная корутина раздаёт их дальше. Важные апдейты (авторизация, сообщения) нельзя терять при переполнении.
- Вызовы: `suspend fun <R : TdApi.Object> send(function: TdApi.Function<R>): Outcome<R>` через `suspendCancellableCoroutine`. Любой `TdApi.Error` превращается в `AppError`. Исключения наружу не летят (кроме `CancellationException`, её пробрасывать).
- Авторизация: `StateFlow<AuthState>` (WaitParameters, WaitPhone, WaitCode, WaitPassword, WaitRegistration, Ready, LoggingOut, Closed). Параметры TDLib выставляются внутри `TdClient` из конфигурации.
- Соединение: `StateFlow<ConnectionState>` (WaitingForNetwork, Connecting, ConnectingToProxy, Updating, Ready) из `updateConnectionState`.
- Логирование TDLib: в release минимальный уровень, в debug выше; лог-файл в `filesDir`. Личные данные в логи не писать.
- Пуш-уведомления пока НЕ делать.

## 7. Данные (`data/`)

- Репозитории отдают `Flow` простых неизменяемых моделей (`ChatItem`, `MessageItem`), а не объекты `TdApi`.
- Кэш чатов и пользователей — в памяти. Менять его может только одна корутина (разбор апдейтов), чтобы не было гонок.
- Список чатов: `loadChats`, `updateChatPosition`, `updateChatLastMessage` и т.д.; порядок по `position.order`; закреплённые; архив. Частые апдейты объединять по времени (примерно 50–100 мс), прежде чем отдавать в UI.
- Сообщения: `getChatHistory` порциями, `openChat`/`closeChat`, `viewMessages`. Поддерживаются только обычный текст и фото; всё остальное — модель `Unsupported` (UI покажет заглушку).
- Файлы: `FilesRepository` — `downloadFile`, прогресс через `Flow`, отмена загрузки при уходе с экрана.
- Публичные функции возвращают `Outcome<T>` или `Flow` с ошибкой внутри состояния.

## 8. Обработка ошибок

`AppError` (sealed) и маппинг:

- `Unauthorized` — код 401 → экран входа.
- `FloodWait(seconds)` — `FLOOD_WAIT_X`, код 420 → в UI обратный отсчёт, повтор строго после ожидания.
- `TooManyRequests` — код 429.
- Ошибки входа: неверный номер, неверный код, неверный пароль, истёкший код — отдельные типы с понятными текстами.
- `Server` — 5xx → повтор (только идемпотентных запросов) с нарастающей паузой.
- `Offline` — когда `ConnectionState` = WaitingForNetwork.
- `Unknown(cause)`.

Правила:

- Состояние экрана — sealed: `Loading / Content / Empty / Error(повторить)`.
- Ошибки показываются плашкой (Snackbar) с действием. В ошибках есть кнопка «Копировать» (код, сообщение, время, версия приложения; без личных данных). Плашка исчезает через 5–10 секунд и при успехе.
- Баннер соединения («Нет сети», «Подключение…») из `ConnectionState`.
- Глобальный обработчик необработанных исключений сохраняет краш-лог в файл, которым можно поделиться.
- Запрещено: `!!`, пустые `catch`, молчаливое проглатывание ошибок, личные данные в логах.

## 9. Интерфейс и скорость

- Тема в `ui/design/`: динамический цвет (Material You) с запасной схемой. Цвета, формы и размеры шрифта берутся только из темы, не хардкодятся.
- Для каждого экрана — `@Preview` основных состояний (загрузка, контент, ошибка, пусто) на фейковых данных, без TDLib и без Firebase.
- В `LazyColumn` всегда `key` и `contentType`. Состояние собирается через `collectAsStateWithLifecycle`. Тяжёлой работы и ввода-вывода в композиции нет.
- Тяжёлую инициализацию (TDLib, Firebase) выносить в фон, чтобы не тормозить запуск. Использовать Splash Screen API.
- Картинки: загружать размер под место (аватар — маленький), сначала миниатюры. Кэши ограничены, всю историю чата в памяти не держать.
- Release: R8 включён, `shrinkResources`. Debug: StrictMode.

## 10. Google Analytics (Firebase Analytics)

- Плагин `com.google.gms.google-services` применяется в `app`. Зависимость `firebase-analytics` подключается через Firebase BoM.
- `google-services.json` уже лежит в проекте (обычно `app/google-services.json`). Не создавай и не меняй его.
- ВАЖНО: из-за суффикса `.beta` в нём должны быть клиенты для ОБОИХ пакетов: `org.ocsigram.lite` и `org.ocsigram.lite.beta`. Если Sync выдаёт «No matching client found for package name», НЕ правь JSON сам: опиши проблему в отчёте — владелец добавит приложение в Firebase Console и заменит файл.
- В `analytics/` один простой класс `Analytics` с функциями `logEvent`, `logScreen`, `setEnabled`. Больше нигде Firebase не используется.
- В Compose экраны сами не отслеживаются, поэтому `screen_view` отправляй вручную при смене маршрута.

Приватность — жёсткие правила:

- НЕЛЬЗЯ отправлять: номер телефона, коды, пароли, тексты сообщений, названия чатов, имена и юзернеймы, Telegram user id, chat id, имена файлов, полный текст ошибок. Не вызывай `setUserId`, не задавай user properties с личными данными.
- МОЖНО: имя экрана, шаг входа (`phone` / `code` / `password`, без значений), тип ошибки (`flood_wait`, `offline`, `server` и т.п.), числовой код ошибки TDLib, версия приложения.
- События: `screen_view`, `login_step`, `login_error`, `error_shown`, `chat_opened` (без идентификатора). Список не раздувать.
- В настройках — переключатель «Анализ использования» (значение хранится в DataStore; при выключении `setAnalyticsCollectionEnabled(false)`). Значение по умолчанию вынеси в одну константу и в отчёте спроси владельца, каким оно должно быть (для пользователей из ЕС может требоваться согласие — не решай сам).

## 11. Этапы

Каждый этап — отдельный коммит/PR. Следующий не начинай, пока владелец не проверит предыдущий в Android Studio.

**Этап 1 — Основа.**
Раздел 3 целиком (пакеты, `.beta`, SDK, ABI, подпись, версии). Папки по разделу 4. `AppContainer`. `common/` (AppError, Outcome, AppLogger). `tdlib/` (TdClient, AuthState, ConnectionState, маппинг ошибок). Папка `ui/design/`: тема Expressive, цвета, шрифты, формы, отступы, несколько базовых элементов и галерея `@Preview`. Один JUnit-тест на маппинг ошибок.
Готово, когда: проект синхронизируется и собирается в Android Studio, release и debug ставятся на устройство одновременно.

**Этап 2 — Аналитика.**
Раздел 10: плагин google-services, класс `Analytics`, `screen_view` при смене маршрута, флаг включения в `AppSettings`. Экрана с переключателем пока нет.

**Этап 3 — Вход.**
Экраны: номер, код, пароль 2FA, регистрация. Все ошибки из раздела 8, FloodWait с отсчётом, плашка с «Копировать», события `login_step` / `login_error` без личных данных.

**Этап 4 — Список чатов (только чтение).**
Загрузка, порядок, закреплённые, архив, аватарка + название + последнее сообщение, заглушка для неподдерживаемых вложений, баннер соединения.

**Этап 5 — Экран чата.**
История (текст и фото), заглушки для остального, отметка прочитанного. Потом отправка обычного текста.

**Этап 6 — Настройки.**
Оформление (динамический цвет и т.п.), переключатель «Анализ использования».

**Этап 7 — Скорость и надёжность.**
Проверка R8-правил и StrictMode, замечания по производительности. Baseline Profile и замеры — только если владелец отдельно попросит.

## 12. Формат отчёта после этапа

1. Что сделано (коротко).
2. Список созданных и изменённых файлов.
3. Что проверить в Android Studio: Sync, Build, запуск, конкретные сценарии (например «ввести неверный код — должна появиться плашка с кнопкой Копировать»).
4. Допущения и известные ограничения.
5. Вопросы к владельцу, если есть.

## 13. Плагины — на будущее

Плагины будут, но способ реализации и язык не выбраны. Сейчас НЕ создавай ничего под них: ни модулей, ни библиотек, ни формата, ни пустого раздела в настройках. Достаточно соблюдать принципы раздела 1 и держать действия от имени аккаунта (отправка, удаление и т.п.) в репозиториях, а не размазанными по экранам.

## 14. Документация

- TDLib: https://core.telegram.org/tdlib
- TDLib, начало работы: https://core.telegram.org/tdlib/getting-started
- Пример TDLib для Android: https://github.com/tdlib/td/tree/master/example/android
- Условия использования Telegram API: https://core.telegram.org/api/terms
- Material 3 Expressive: https://m3.material.io/blog/building-with-m3-expressive
- Compose Material 3 (релизы): https://developer.android.com/jetpack/androidx/releases/compose-material3
- Compose Material 3 (руководство): https://developer.android.com/develop/ui/compose/designsystems/material3
- Производительность Compose: https://developer.android.com/develop/ui/compose/performance
- Ручное внедрение зависимостей: https://developer.android.com/training/dependency-injection/manual
- Фабрики ViewModel: https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-factories
- Navigation Compose: https://developer.android.com/develop/ui/compose/navigation
- DataStore: https://developer.android.com/topic/libraries/architecture/datastore
- Kotlin Flow: https://kotlinlang.org/docs/flow.html
- Coil: https://coil-kt.github.io/coil/
- Version catalogs: https://docs.gradle.org/current/userguide/version_catalogs.html
- Варианты сборки и applicationIdSuffix: https://developer.android.com/build/build-variants
- Подпись приложения: https://developer.android.com/studio/publish/app-signing
- ABI в Android NDK: https://developer.android.com/ndk/guides/abis
- Страница памяти 16 КБ: https://developer.android.com/guide/practices/page-sizes
- Firebase для Android, настройка: https://firebase.google.com/docs/android/setup
- Firebase Analytics для Android: https://firebase.google.com/docs/analytics/get-started?platform=android
- Плагин Google Services: https://developers.google.com/android/guides/google-services-plugin
- Release notes Firebase Android SDK: https://firebase.google.com/support/release-notes/android

Если ссылка не открылась — найди страницу по названию.
