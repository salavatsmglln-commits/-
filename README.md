# ПромТехСнаб — нативное Android-приложение

Нативный порт `PTSv15.py` (Flask + SQLite) на **Kotlin + Jetpack Compose**.
Это **не WebView-обёртка и не веб-приложение**: весь интерфейс — нативные
Compose-компоненты, вся логика и база данных работают локально на устройстве.

- Пакет: `ru.promtechsnab.pts`
- Версия: `mobile-04-12-2026-v18` (как `APP_VERSION` в оригинале)
- minSdk 26 (Android 8.0+), targetSdk 35
- Сборка: Android Studio (Koala Feature Drop 2024.1.2 или новее), JDK 17 входит в Android Studio

---

## 1. Как собрать APK в Android Studio

1. Распакуйте архив проекта в любую папку (путь без кириллицы и пробелов — надёжнее).
2. Откройте Android Studio → **Open** → выберите папку `PTSnative`
   (ту, где лежит `settings.gradle.kts`).
3. Дождитесь окончания Gradle Sync (первый раз скачиваются зависимости, 2–10 минут).
   Android Studio сама создаст `local.properties` с путём к вашему SDK.
4. Соберите APK:
   - **Build → Build App Bundle(s) / APK(s) → Build APK(s)** — отладочный APK;
   - или **Build → Generate Signed App Bundle / APK… → APK** — подписанный APK
     для установки (создайте keystore, если его нет: `Create new…`).
5. Готовый файл:
   - debug: `app/build/outputs/apk/debug/app-debug.apk`
   - release: `app/build/outputs/apk/release/app-release.apk`
6. Перекиньте APK на телефон и установите (разрешив установку из неизвестных
   источников). Debug-APK устанавливается сразу, release нужно подписать.

Из командной строки (если установлен JDK 17 и Android SDK):

```bash
./gradlew assembleDebug          # Linux/macOS
gradlew.bat assembleDebug        # Windows
```

> Если Android Studio предложит обновить Gradle/AGP — можно согласиться,
> проект совместим. Если предложит обновить JDK — используйте встроенный JBR 17+.

---

## 1а. Сборка в облаке через GitHub Actions (без Android Studio)

В проекте уже есть workflow `.github/workflows/android.yml`.

1. Создайте репозиторий на GitHub (можно приватный).
2. Загрузите туда **содержимое папки `PTSnative`** (чтобы `settings.gradle.kts`
   и папка `.github` лежали в корне репозитория). Через веб-интерфейс:
   **Add file → Upload files** — перетащите всё содержимое папки; либо через git:
   ```bash
   cd PTSnative
   git init && git add . && git commit -m "PTS native"
   git branch -M main
   git remote add origin https://github.com/ВАШ_АККАУНТ/ВАШ_РЕПО.git
   git push -u origin main
   ```
   Важно: папка `.github` — скрытая; убедитесь, что она попала в репозиторий
   (в веб-загрузчике включите показ скрытых файлов или добавьте файл вручную:
   **Add file → Create new file** → имя `.github/workflows/android.yml`).
3. Каждый push в `main`/`master` запускает сборку автоматически.
   Ручной запуск: вкладка **Actions → Android APK → Run workflow**.
4. Через ~5–10 минут откройте завершённый запуск — внизу блок **Artifacts**:
   - **PTS-debug-apk** — `app-debug.apk`, ставится на телефон сразу;
   - **PTS-release-apk** — release-сборка (см. подпись ниже).
   Артефакт скачивается zip-архивом, внутри — APK. Хранится 30 дней.

### Подпись release (необязательно, но рекомендуется)

Без keystore release собирается неподписанным (`app-release-unsigned.apk`)
и не устанавливается — для установки используйте debug или подпишите release:

1. Создайте keystore (один раз, на любом ПК с JDK):
   ```bash
   keytool -genkeypair -v -keystore pts.jks -alias pts -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Закодируйте его в base64:
   - Linux/macOS: `base64 -w0 pts.jks`
   - Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("pts.jks"))`
3. В репозитории: **Settings → Secrets and variables → Actions → New repository secret** — добавьте 4 секрета:
   | Секрет | Значение |
   |---|---|
   | `PTS_KEYSTORE_BASE64` | base64-строка из шага 2 |
   | `PTS_KEYSTORE_PASSWORD` | пароль хранилища |
   | `PTS_KEY_ALIAS` | `pts` (алиас из шага 1) |
   | `PTS_KEY_PASSWORD` | пароль ключа |
4. Перезапустите сборку — в артефакте **PTS-release-apk** будет подписанный
   `app-release.apk`, готовый к установке. Храните `pts.jks`: обновления
   приложения можно ставить только поверх версии, подписанной тем же ключом.

---

## 2. Что перенесено из Python-версии

### База данных — один в один
Файл `workshop_pro.db` создаётся в памяти приложения с **той же схемой**, что
`init_db()` в `PTSv15.py`: `users`, `tasks`, `task_comments`, `custom_tabs`,
`products`, `stock_items`, `stock_reservations`, `workshop_needs`,
`schedule_meta`, `timesheet_workers`, `timesheet_archives`, `attachments`,
`messages`, `chat_groups`, `chat_group_members`, `chat_favorites`,
`chat_favorite_files`, `chat_reads`, `chat_mutes`, `chat_hidden_dms`,
`chat_revisions`, `profile_photos`, `app_settings`,
`user_notification_prefs`, `notification_events`, `presence_sessions`.
Те же колонки, индексы, значения по умолчанию и форматы дат
(`ДД.ММ.ГГГГ ЧЧ:ММ`, ISO-дедлайны, `yyyy-MM-dd HH:mm:ss` для изделий).

Пароли совместимы с `werkzeug.security`: новые хешируются
`pbkdf2:sha256:600000`, проверяются и `pbkdf2`, и `scrypt` — то есть базу,
созданную Python-версией, можно подложить в приложение без сброса паролей.

### Бизнес-логика — точный порт
- **Заказы**: добавление/редактирование/удаление, статусы `В работе / Готово / Долг`,
  подтверждение количества (недобор → «Долг», излишек → склад), закрытие долга
  вручную, возврат завершённого заказа в работу, «Изготовлено всего»,
  комментарии, вложения, пометка «Новое» (`new_hours`), просрочка, фильтры
  (поиск, заказчик, статус, даты), сортировка, очистка архива, CSV-экспорт.
- **Расчёты**: `Отпил = L чист + otpil_add`, `L общ = (Отпил + zapas) × (кол-во − в наличии)`,
  показ от 1000 мм в метрах — как `calc_lengths` / `fmt_length`.
- **Склад**: объединение дублей (`merge_stock_rows`), резервирование под заказ
  (`reserve_stock_for_task`), списание при готовности (`apply_stock_reservations`),
  возврат при возврате в работу (`restore_stock_reservations`), излишки
  (`adjust_stock_qty` / `update_task_surplus`), свободный остаток, порог
  предупреждения, запрет удаления зарезервированного, CSV.
- **Изделия и заказчики**: автокаталог `products` при создании заказа,
  группировка по заказчикам, редактирование/удаление изделия, быстрый заказ
  из базы (предзаполнение), счётчик заказов.
- **Закуп**: активный список и архив, добавление/выполнение/возврат/правка/удаление, CSV.
- **График и табель**: 3 смены с составом, период (1–31 день), отметки
  `1/2/3/В/О/Б` + доп. часы `1–8`, итоги по сотруднику и цеху, архивы табелей
  (сохранить/восстановить/удалить/просмотр), CSV.
- **Пользователи**: регистрация (первый — администратор), роли
  `Оператор / Наладчик / Администратор`, защита последнего администратора,
  удаление пользователя с чисткой связанных данных, профиль (ФИО, дата
  рождения, телефон, должность, навыки, о себе), до 5 фото профиля.
- **Чат**: общий чат, личные сообщения, группы (создание, участники, владелец,
  выход/удаление), ответы-цитаты, вложения (фото/видео/аудио/файлы), голосовые
  сообщения (запись и playback), избранное, поиск, непрочитанные, mute,
  очистка истории, удаление чата, скрытие личных чатов.
- **Настройки**: оформление (15 цветов + размер шрифта — те же ключи, что
  `pts_appearance_v3`), производство и склад (`new_hours`, `otpil_add`, `zapas`,
  `chat_poll_seconds`, `stock_warning_qty` с теми же лимитами), уведомления
  по категориям.
- **Уведомления**: локальные системные уведомления вместо Web Push
  (новый заказ, просрочка, завершение, закуп, график), периодическая проверка
  просрочки через WorkManager, дедупликация через `notification_events`.

### Оформление
Тёмная тема с действующими дефолтами оригинала (JS-объект `defaults`
и итоговый `:root` в `PTSv15.py`): фон `#0e1621`, карточки `#17212b`,
текст `#f5f7fa`, субтекст `#8e9fad`, рамки `#243140`, акцент `#3390ec`,
градиент меню `#3390ec → #2aabee`, входящие `#182533`, исходящие `#2b5278`,
шрифт 15px. Бейджи статусов (`#fbbf24` / `#34d399` / `#f87171`), «Новое»
(`#10b981 → #06b6d4`), «изготовлено» `#38bdf8` и сводка («В работе» `#f5a623`,
«Просрочено» `#ff595a`, «Долг» `#ff9500`, «Готово» `#4cd964`, «Склад» `#5eb5f7`,
«Закуп» `#64b5f6`) — теми же цветами. Все 15 цветов и размер шрифта (12–24)
настраиваются в «Настройки → Оформление», как в веб-версии.

### Тесты
`app/src/test/…/LogicTest.kt` — 15 юнит-тестов порта логики: расчёты длин,
форматирование чисел/дат, итоги табеля, подписи дней, подтверждение,
совместимость паролей с werkzeug (pbkdf2 и scrypt, эталонные хеши из Python).
Запуск: `./gradlew testDebugUnitTest`.

---

## 3. Структура проекта

```
PTSnative/
├── settings.gradle.kts, build.gradle.kts, gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper/…
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/…                        # иконка, тема, FileProvider
        └── java/ru/promtechsnab/pts/
            ├── PtsApp.kt                # Application + WorkManager (просрочка)
            ├── MainActivity.kt          # единственная Activity (Compose)
            ├── data/
            │   ├── Db.kt                # схема SQLite = init_db()
            │   ├── DbUtils.kt           # расширения курсора/БД
            │   ├── Models.kt            # модели строк
            │   ├── Repo.kt              # ядро: сессия, пользователи, настройки
            │   ├── RepoTasks.kt         # заказы, вкладки, изделия, закуп
            │   ├── RepoStock.kt         # склад: резервы, списание, излишки
            │   ├── RepoSchedule.kt      # график и табель
            │   ├── RepoChat.kt          # чат, группы, избранное
            │   ├── RepoProfile.kt       # фото профиля
            │   └── RepoExport.kt        # CSV (BOM + «;», как csv_response)
            ├── util/
            │   ├── Format.kt            # fmt_num, calc_lengths, даты…
            │   ├── Passwords.kt         # werkzeug-совместимые хеши
            │   ├── Files.kt             # вложения, фото, открытие файлов
            │   └── Notify.kt            # локальные уведомления
            ├── vm/AppVm.kt              # состояние приложения
            └── ui/                      # экраны (Compose)
                ├── Theme.kt, Common.kt, AppRoot.kt, AuthScreen.kt
                ├── TasksScreen.kt, StockScreen.kt, NeedsScreen.kt
                ├── CustomersScreen.kt, ScheduleScreen.kt
                ├── PeopleScreens.kt, ProfileScreen.kt, SettingsScreen.kt
                └── ChatScreen.kt
```

---

## 4. Важные отличия от серверной версии (осознанные)

1. **Локальная база.** Оригинал — сервер Flask, к которому подключаются
   несколько компьютеров. APK хранит базу на устройстве: все пользователи,
   заказы и чаты живут в одной локальной БД (можно зарегистрировать несколько
   сотрудников и переключаться входом). Схема БД идентична, поэтому при
   желании позже можно добавить синхронизацию с сервером, не меняя таблицы.
2. **Web Push → локальные уведомления.** VAPID, service worker и PWA-манифест
   не нужны нативному приложению; категории уведомлений сохранены.
3. **Видеокружки.** Запись голосовых сообщений есть; видео отправляется
   файлом из галереи (тип `circle` в БД поддержан). Камера-кружок не включён.
4. **Поиск чата** работает через регистронезависимый поиск с `ё→е`
   (как fallback-режим Python без FTS5).
5. CSRF/сессии Flask заменены локальной сессией; права ролей проверяются
   в репозитории так же, как `need_admin()`.

---

## 5. Первый запуск

1. Установите APK и откройте приложение.
2. Вкладка **Регистрация** → создайте первого пользователя — он получит роль
   **Администратор**.
3. Дальше всё как в веб-версии: заказы, склад, закуп, график, чаты.

Данные приложения: `/data/data/ru.promtechsnab.pts/databases/workshop_pro.db`
и файлы `/data/data/ru.promtechsnab.pts/files/uploads/`.
