# OcsiGram — Этап 1.1: исправления после этапа 1

## 0. Правила

- Действуют все правила из `OCSIGRAM_ARCHITECTURE.md` (разделы 1 и 2): один Gradle-модуль `app`, никаких новых библиотек без необходимости, НЕ создавать workflow GitHub Actions, НЕ запускать Gradle в Codespaces, не трогать бинарные файлы TDLib.
- Делай только то, что описано в этом файле. Этап 2 (Firebase) и дальнейшие этапы не начинай.
- Части A и B независимы. Часть B выполняй только если выполнено условие в её начале. После работы выдай отчёт по формату раздела 12 файла `OCSIGRAM_ARCHITECTURE.md`.
- Это задание уточняет раздел 3 основного файла: `targetSdk = 36` (а не равен `compileSdk`).

## Часть A. Исправления (TDLib для них не нужен)

### A1. Версии Gradle и compileSdk (без этого не пройдёт Sync)

Проблема 1. В `gradle/libs.versions.toml` указан AGP 9.5.3, а в `gradle/wrapper/gradle-wrapper.properties` — Gradle 9.5.0. Согласно официальным заметкам к релизу, AGP 9.5 требует Gradle не ниже 9.6.0.

- Поменяй в `gradle-wrapper.properties` только `distributionUrl` на `gradle-9.6.0-bin.zip`. Остальные строки и `gradle-wrapper.jar` не трогай.

Проблема 2. Используется Compose BOM 2026.12.00, а `compileSdk = 36`. По заметкам к ноябрьскому релизу Compose 2026 (BOM 2026.11.01), для этой линейки нужен compileSdk 37.1; у более нового BOM требование не ниже.

- Задай `compileSdk` как API 37 с minor-версией 1. В AGP 9 для этого используется блок вида `compileSdk { version = release(37) { minorApiLevel = 1 } }`. Сверь точный синтаксис с документацией AGP и не угадывай, если он отличается.
- `targetSdk` оставь равным 36.
- Версию `material3` отдельно не фиксируй: убери `material3` из `[versions]` и `version.ref` у библиотеки, пусть версию задаёт BOM. Перед этим проверь по таблице соответствия BOM, что для 2026.12.00 там material3 не ниже 1.5.0.
- В отчёте напиши владельцу: для сборки нужен Android SDK Platform 37.1 (SDK Manager в Android Studio) и достаточно новая Android Studio для AGP 9.5.

Ссылки:
- https://developer.android.com/build/releases/agp-9-5-0-release-notes
- https://developer.android.com/build/releases/gradle-plugin
- https://developer.android.com/blog/posts/jetpack-compose-november-2026-release
- https://developer.android.com/develop/ui/compose/bom/bom-mapping

### A2. `.gitignore`

Сейчас не игнорируются папка `app/build/` (правило `/build/` действует только в корне), `.idea/` и файлы ключей. Добавь, не удаляя существующие строки:

```
build/
.idea/
*.jks
*.keystore
```

Если `app/src/main/assets/tdlib.properties` уже закоммичен — удали этот файл (см. A3).

### A3. `api_id` и `api_hash` не должны попадать в git

Сейчас значения читаются из `app/src/main/assets/tdlib.properties`. Этот файл не игнорируется git, поэтому настоящие значения попали бы на GitHub.

- Удали `app/src/main/assets/tdlib.properties`.
- В `app/build.gradle.kts` прочитай `config/tdlib.properties`; если его нет — `config/tdlib.properties.example`. Сделай из него два поля `BuildConfig`: `TDLIB_API_ID` (int, если значение не число — 0) и `TDLIB_API_HASH` (String, с правильным экранированием кавычек).
- Если `api_id` равен 0 — выведи в Gradle предупреждение (`logger.warn`), сборку не прерывай.
- `TdClient` должен брать значения из `BuildConfig`, а не из assets.
- Файл `config/tdlib.properties` остаётся в `.gitignore`, `config/tdlib.properties.example` остаётся в репозитории.

### A4. Манифест

- `android:allowBackup="false"`: в папке приложения будет база TDLib с данными сессии, её нельзя отправлять в облачную резервную копию.
- Добавь на `<application>` атрибут `android:enableOnBackInvokedCallback="true"` (предиктивный жест «назад»).

Ссылки:
- https://developer.android.com/identity/data/autobackup

### A5. Правила R8 для TDLib (release собирается с `isMinifyEnabled = true`)

Нативная библиотека TDLib вызывает Java-классы по именам, поэтому R8 не должен их переименовывать или удалять. В `app/proguard-rules.pro` добавь:

```
-keep class org.drinkless.tdlib.** { *; }
```

Ссылка: https://developer.android.com/topic/performance/app-optimization/add-keep-rules

### A6. `ErrorMapper` и `AppError`

- Насколько известно, TDLib возвращает flood wait как ошибку с кодом 429 и текстом вида `Too Many Requests: retry after 17`. Сейчас код 429 всегда превращается в `TooManyRequests`, и число секунд теряется. Исправь: для кода 429 найди в тексте число после `retry after` (без учёта регистра) и верни `FloodWait(секунды)`; если числа нет — `TooManyRequests`. Обработку `FLOOD_WAIT_X` оставь.
- Добавь в `AppError.Unknown` поля `code: Int? = null` и `message: String? = null`, чтобы в кнопке «Копировать ошибку» были код и текст TDLib. `ErrorMapper` заполняет их для неопознанных ошибок.
- Обнови тесты `ErrorMapperTest`: для неопознанной ошибки проверяй `is AppError.Unknown`, а не равенство. Добавь тесты: 429 с `retry after 17` → `FloodWait(17)`; 429 без числа → `TooManyRequests`; `PHONE_NUMBER_INVALID`; `PASSWORD_HASH_INVALID`; `PHONE_CODE_INVALID`.

### A7. Edge-to-edge

С `targetSdk 36` приложение рисуется под системными панелями.

- В `MainActivity` вызови `enableEdgeToEdge()` до `setContent`.
- Корневой контейнер галереи `OcsiFoundationPreview` должен учитывать системные отступы (`Modifier.safeDrawingPadding()` или `Scaffold`).

Ссылка: https://developer.android.com/develop/ui/compose/system/system-bars

### A8. Элементы в `ui/design/Components.kt`

- Каждый элемент получает параметр `modifier: Modifier = Modifier` (первым из необязательных, после обязательных параметров) и применяет его к корневому composable.
- Кнопки: вместо `.size(height = ..., width = ...)` используй `.heightIn(min = OcsiSize.buttonHeight)`.
- `OcsiTextField`: убери фиксированный `size(...)`, чтобы поле не ломалось при ошибке и крупном шрифте. Добавь необязательный `supportingText: String? = null` (текст ошибки под полем).
- `OcsiErrorBanner`: строку «Копировать» вынеси в `strings.xml` (`action_copy`) и бери через `stringResource`.
- `OcsiAvatar`: замени вложенный `Column` на `Box` с `contentAlignment = Alignment.Center`.
- Убери дублирующиеся `@Preview` из `Components.kt`, оставь галерею в `FoundationPreview.kt`. В превью передай `dynamicColor = false`, чтобы дизайн не зависел от обоев.
- В `strings.xml` удали неиспользуемую `app_name_beta` (имя беты задаётся через `resValue` в `build.gradle.kts`).

### A9. `AppLogger` и порядок запуска

- В `AppLogger` добавь простой журнал в памяти (кольцевой буфер на последние ~300 строк): `d(tag, message)`, `e(tag, message, throwable?)`, `dump(): String` (для кнопки «Копировать лог»). В debug дублируй в logcat. Не логируй личные данные.
- В `OcsiApp.onCreate` сначала установи обработчик падений, потом создавай `AppContainer`.

## Часть B. TdClient без reflection

**Условие.** Выполняй эту часть, только если в проекте уже есть Java-классы TDLib: `app/src/main/java/org/drinkless/tdlib/Client.java` и `TdApi.java` (проверь первую строку `package` в них). Если файлов нет — НЕ выполняй часть B, не создавай заглушки и напиши об этом в отчёте.

`TdApi.java` очень большой. Не читай его целиком: ищи нужные классы через поиск по файлу (`SetTdlibParameters`, `Error`, `UpdateAuthorizationState`, `UpdateConnectionState`, `Client.ResultHandler`, `Client.ExceptionHandler`).

Сейчас `TdClient.kt` работает через reflection и `Proxy`. Это хрупко (ломается под R8) и содержит ошибки: ошибка TDLib приходит в обработчик результата как объект `TdApi.Error`, а код считает любой результат успехом; параметры TDLib не отправляются; сбой загрузки библиотеки скрывается. Перепиши класс на прямые вызовы:

1. Никакого reflection, `Proxy`, `Any`. Типы только из `org.drinkless.tdlib`.
2. Загрузка библиотеки: `System.loadLibrary("tdjni")`, ловить `Throwable` (в том числе `UnsatisfiedLinkError`). При сбое запиши в `AppLogger.e` и переведи `authState` в `AuthState.Failed(error)`. Клиент в этом случае не создавай.
3. Добавь в `AuthState` вариант `Failed(val error: AppError)`.
4. Уровень логов TDLib задай через `Client.execute(TdApi.SetLogVerbosityLevel(...))` до создания клиента: в release минимальный (1), в debug побольше (3).
5. `Client.create(...)` с обработчиком апдейтов, который только кладёт апдейт в `Channel` (быстро, без работы в потоке TDLib). Разбирает канал одна корутина.
6. `suspend fun <R : TdApi.Object> send(function: TdApi.Function<R>): Outcome<R>`. Если в этих классах `Function` не generic, используй `TdApi.Function` и `Outcome<TdApi.Object>`. Правила:
   - результат `TdApi.Error` → `Outcome.Failure(ErrorMapper.fromTdError(error.code, error.message))`;
   - исключение из ExceptionHandler → `Outcome.Failure(AppError.Unknown(cause = e))`;
   - продолжение корутины возобновляется ровно один раз (проверяй `isActive`);
   - если клиент не создан — `Failure`, а не падение.
7. Когда приходит `UpdateAuthorizationState` с `AuthorizationStateWaitTdlibParameters`, отправь `TdApi.SetTdlibParameters`. Состав полей и порядок аргументов конструктора зависят от версии TDLib — возьми их из имеющегося `TdApi.java`, не угадывай. Значения: каталоги `filesDir/tdlib` (база) и `filesDir/tdlib-files` (файлы); использование файловой базы, базы чатов и базы сообщений — включено; секретные чаты — выключены; тестовый DC — выключен; ключ шифрования базы — пустой `ByteArray(0)`; `apiId` и `apiHash` из `BuildConfig`; язык системы, модель устройства (`Build.MODEL`), версия Android (`Build.VERSION.RELEASE`), версия приложения (`BuildConfig.VERSION_NAME`). Если `api_id == 0` — не вызывай TDLib, переведи `authState` в `Failed` с понятным сообщением. Ошибка отправки параметров → `Failed`.
8. Сопоставление состояний через `is`-проверки по типам TDLib (`AuthorizationStateWaitPhoneNumber` и т.д., `ConnectionStateReady` и т.д.), а не по `simpleName`. Неизвестное состояние — оставить прежнее и записать в лог.
9. Добавь публичный `val updates: SharedFlow<TdApi.Update>` (без replay, буфер около 256). Корутина разбора сначала обрабатывает авторизацию и соединение, потом отправляет апдейт в `updates`. Он понадобится слою `data/` на этапах 4–5.
10. `client` помечен `@Volatile`. Метод `close()` отправляет `TdApi.Close()`, после `AuthorizationStateClosed` останавливает scope.
11. Пуш-уведомления, чаты и сообщения на этом этапе не делай.

Ссылки:
- https://core.telegram.org/tdlib/getting-started
- https://core.telegram.org/tdlib/docs/classtd_1_1td__api_1_1set_tdlib_parameters.html
- https://github.com/tdlib/td/tree/master/example/android

Если ссылка не открылась — найди страницу по названию.

## Отчёт

По формату из `OCSIGRAM_ARCHITECTURE.md`, раздел 12. В пункте «Что проверить в Android Studio» обязательно: Sync без ошибок; сборка debug и release; запуск галереи с включённым edge-to-edge (контент не под системными панелями); `git status` после сборки не показывает файлы из `app/build/`; запуск тестов `ErrorMapperTest`. Для части B ещё: запуск на устройстве или эмуляторе и состояние входа в `AuthState` (ожидается `WaitPhone`, если `api_id` задан и библиотека найдена).
