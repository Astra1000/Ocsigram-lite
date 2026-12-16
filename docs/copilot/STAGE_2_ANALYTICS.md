# OcsiGram — Этап 2: аналитика (и подготовка папок)

## 0. Правила

- Действуют все правила из `OCSIGRAM_ARCHITECTURE.md` (разделы 1, 2 и 10): один Gradle-модуль `app`, никаких лишних библиотек, НЕ создавать workflow GitHub Actions, НЕ запускать Gradle в Codespaces, не трогать бинарные файлы TDLib.
- Делай только то, что описано здесь. Часть B из `STAGE_1_1_FIXES.md` (переписывание `TdClient`) НЕ выполняй: файлов TDLib в проекте ещё нет, владелец добавит их сам.
- Не удаляй и не переименовывай ничего, кроме явно перечисленного.
- В конце выдай отчёт по формату раздела 12 файла `OCSIGRAM_ARCHITECTURE.md`.

## Часть 0. Папки и мелкая уборка

### 0.1. Пустые папки под файлы TDLib

Git не хранит пустые папки, поэтому положи в каждую пустой файл `.gitkeep`:

- `app/src/main/java/org/drinkless/tdlib/.gitkeep`
- `app/src/main/jniLibs/arm64-v8a/.gitkeep`
- `app/src/main/jniLibs/x86_64/.gitkeep`

Файлы `Client.java`, `TdApi.java` и `libtdjni.so` НЕ создавай и не подставляй заглушки: владелец добавит настоящие сам. Проверь, что `.gitignore` не игнорирует эти папки и файлы `.gitkeep`.

### 0.2. Документы

- Создай папку `docs/copilot/` и перенеси туда `OCSIGRAM_ARCHITECTURE.md`, `STAGE_1_1_FIXES.md` и этот файл (`STAGE_2_ANALYTICS.md`), чтобы корень репозитория остался чистым.
- В `OCSIGRAM_ARCHITECTURE.md`, раздел 3, исправь строки про SDK так, как сейчас в `app/build.gradle.kts`: `compileSdk` 37 с minor-версией 1 (нужен Compose из BOM), `targetSdk` 36, Gradle 9.6.0 (минимум для AGP 9.5).

### 0.3. `app/build.gradle.kts`

- Удали `testInstrumentationRunner` (папки `androidTest` нет).
- Удали `isDebuggable = true` в `debug` (это значение по умолчанию).
- Больше ничего в этом файле в рамках уборки не меняй.

## Часть 1. Firebase Analytics

Подробные требования к приватности и набору событий — в разделе 10 файла `OCSIGRAM_ARCHITECTURE.md`. Здесь они уточнены под текущее состояние проекта (навигации ещё нет, TDLib-файлов нет).

### 1.1. Зависимости и плагин

В `gradle/libs.versions.toml` добавь последние СТАБИЛЬНЫЕ версии (сверь по release notes, не угадывай):

- Firebase BoM и библиотека `com.google.firebase:firebase-analytics` (версию берёт BOM).
- Gradle-плагин `com.google.gms.google-services`. Убедись, что выбранная версия поддерживает AGP 9.5. Если такой нет — остановись и напиши об этом в отчёте.
- `androidx.datastore:datastore-preferences`.

Плагин `com.google.gms.google-services` объяви в корневом `build.gradle.kts` с `apply false`, а в `app/build.gradle.kts` примени его ТОЛЬКО если существует файл `app/google-services.json` (например `pluginManager.apply("com.google.gms.google-services")` внутри `if`). Если файла нет, выведи `logger.warn`: аналитика отключена. Причина: файл лежит в `.gitignore` и есть только на компьютере владельца; Sync на другой машине не должен падать.

`google-services.json` не создавай и не меняй.

### 1.2. Манифест: сбор выключен до чтения настройки

В `<application>` добавь:

```xml
<meta-data
    android:name="firebase_analytics_collection_enabled"
    android:value="false" />
```

Так Firebase ничего не отправляет, пока приложение не прочитает настройку пользователя и не включит сбор программно.

### 1.3. Настройки (`settings/AppSettings.kt`)

- Класс `AppSettings(context)` на DataStore Preferences. Экземпляр DataStore создаётся один (`preferencesDataStore` как свойство верхнего уровня).
- `val analyticsEnabled: Flow<Boolean>` со значением по умолчанию из `BuildConfig.ANALYTICS_DEFAULT_ENABLED`.
- `suspend fun setAnalyticsEnabled(enabled: Boolean)`.
- В `app/build.gradle.kts` добавь `buildConfigField("boolean", "ANALYTICS_DEFAULT_ENABLED", "true")` в `defaultConfig`. Это единственное место, где владелец меняет значение по умолчанию. Для бета-сборки данные идут в отдельное приложение Firebase (другой пакет), поэтому значение одно для всех сборок.
- Чтение из DataStore не должно блокировать главный поток.

### 1.4. Класс `Analytics` (`analytics/Analytics.kt`)

Единственное место проекта, где используется Firebase.

- `class Analytics(context: Context)`.
- Если Firebase не инициализирован (нет `google-services.json`, проверка через `FirebaseApp.getApps(context).isNotEmpty()`), все методы ничего не делают. Один раз запиши в `AppLogger.d`, что аналитика отключена. Приложение не должно падать.
- `fun logEvent(name: String, params: Map<String, Any> = emptyMap())`. Значения только `String`, `Int`, `Long`, `Double`, `Boolean`. Собирай `Bundle` вручную.
- `fun logScreen(name: String)` — событие `screen_view` с параметром `screen_name`.
- `fun setEnabled(enabled: Boolean)` — вызывает `setAnalyticsCollectionEnabled`.
- Любое исключение ловится и пишется через `AppLogger.e`. Пустых `catch` нет.
- В отдельном `object AnalyticsEvents` задай константами ТОЛЬКО события из раздела 10: `screen_view`, `login_step`, `login_error`, `error_shown`, `chat_opened`, и разрешённые ключи параметров (`screen_name`, `step`, `error_type`, `error_code`). В комментарии (KDoc) к объекту перечисли, что отправлять нельзя (раздел 10, «Приватность»). Не вызывай `setUserId`, не задавай user properties.

### 1.5. Подключение в приложение

- В `AppContainer` создай `AppSettings` и `Analytics`.
- При запуске, в фоновой корутине (не в главном потоке и не блокируя старт), собирай `settings.analyticsEnabled` и передавай значение в `analytics.setEnabled(...)`.
- В `MainActivity` один раз при показе экрана (`LaunchedEffect(Unit)`) вызови `analytics.logScreen("design_gallery")`. Это временная проверка: когда на этапе 3 появится навигация, `screen_view` будет отправляться при смене маршрута.
- Переключателя в настройках пока нет: экран настроек делается на этапе 6.

### 1.6. Чего НЕ делать

- Не добавляй Crashlytics, Cloud Messaging и другие сервисы Firebase.
- Не отправляй ничего, что запрещено в разделе 10 (номера, коды, тексты, названия чатов, идентификаторы и т.п.).
- Не создавай новых Gradle-модулей.

## Документация

- Firebase для Android, настройка: https://firebase.google.com/docs/android/setup
- Firebase Analytics для Android: https://firebase.google.com/docs/analytics/get-started?platform=android
- Логирование событий: https://firebase.google.com/docs/analytics/events?platform=android
- Управление сбором данных: https://firebase.google.com/docs/analytics/configure-data-collection?platform=android
- Плагин Google Services: https://developers.google.com/android/guides/google-services-plugin
- Release notes Firebase Android SDK: https://firebase.google.com/support/release-notes/android
- DataStore: https://developer.android.com/topic/libraries/architecture/datastore

Если ссылка не открылась — найди страницу по названию.

## Отчёт: что проверить в Android Studio

1. Sync без ошибок — и с файлом `app/google-services.json`, и без него (во втором случае только предупреждение).
2. В `google-services.json` должны быть клиенты для обоих пакетов: `org.ocsigram.lite` и `org.ocsigram.lite.beta` (в файле поиском по `package_name`). Если второго нет — владелец добавит Android-приложение в Firebase Console и заменит файл.
3. Сборки debug и release; запуск галереи на устройстве.
4. Папки `java/org/drinkless/tdlib`, `jniLibs/arm64-v8a`, `jniLibs/x86_64` видны в режиме Project.
5. Юнит-тесты `ErrorMapperTest` проходят.
6. Для проверки событий: Firebase Console → DebugView, включение через `adb shell setprop debug.firebase.analytics.app org.ocsigram.lite.beta`.
