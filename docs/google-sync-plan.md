# План інтеграції з Google Tasks та Google Calendar

Дата: 2026-10-24. Стан проєкту на момент плану: Room v3 (`tasks`), `TaskRepository` як єдина точка запису, нагадування через `AlarmManager`, Glance‑віджет, мережевого стеку немає, екрана налаштувань немає.

## 1. Мета і межі

**Хочемо:**
- Задачі з додатка з'являються в Google Tasks (і автоматично — у Google Calendar, Gmail, на інших пристроях) і навпаки: зміни в Google Tasks приходять у додаток.
- Задачі з конкретним часом (`dueTime`) з'являються в Google Calendar як події з нагадуванням.
- Усе працює без відкритого додатка (фонова синхронізація) і не псує швидкість: локальна БД залишається джерелом правди для UI та віджета, мережа ніколи не стоїть на шляху кліку.

**Не робимо (поки):**
- Кілька Google‑акаунтів одночасно.
- Синхронізацію пріоритету та окремого часу нагадування в Google Tasks: API їх не має. Ці поля лишаються локальними.
- Повну двосторонню синхронізацію з Calendar у першій версії (див. фазу 3).

**Важливий факт:** Google Tasks із датою вже показуються в Google Calendar як задачі на день. Тому синхронізація з Tasks сама по собі дає «задачі в календарі». Окрема інтеграція з Calendar API потрібна лише для задач із часом (щоб вони займали слот і давали нагадування Calendar).

## 2. Ключові рішення

| Питання | Рішення | Чому |
|---|---|---|
| Як авторизуватись | Credential Manager (Sign in with Google) + `AuthorizationClient` з play‑services‑auth для OAuth‑скоупів | Старий `GoogleSignIn` застарілий. `AuthorizationClient.authorize()` після першої згоди повертає access token без UI, тож працює з фонового Worker. Токени зберігає Google Play services, у додатку секретів немає. |
| Як ходити в API | Ktor client (OkHttp engine) + kotlinx.serialization, власні тонкі DTO | Офіційні `google-api-services-*` тягнуть Guava/HTTP‑клієнт Google і помітно збільшують APK та час старту. REST у Tasks і Calendar маленький. |
| Calendar: REST чи `CalendarContract` | REST (Calendar API v3) | Уже є OAuth для Tasks, одна модель синхронізації, можна писати `extendedProperties` для зв'язку події з задачею і читати зміни через `syncToken`. `CalendarContract` — запасний варіант, якщо Tasks відкладемо: без OAuth і Cloud‑проєкту, але потрібні runtime‑дозволи `READ/WRITE_CALENDAR` і немає надійного зв'язку «подія ↔ задача». |
| Фон | WorkManager: періодична робота (15 хв, мінімум) + одноразова з затримкою 5 с після кожної локальної зміни + при старті `MainActivity` | WorkManager сам дає backoff, обмеження «є мережа», переживає перезавантаження. |
| Конфлікти | Last‑writer‑wins по полях на рівні задачі: порівнюємо `updatedAt` локально з `updated` у Google; при рівності перемагає Google | Один користувач, одні руки. Складніший merge не окупиться. |
| Видалення | М'яке: tombstone у таблиці зв'язків до успішного видалення в Google | Зараз `deleteTask` робить hard delete, після нього нечого штовхати в API. |
| Куди синхронізувати | Окремий список Google Tasks «Todo» (створюємо або обираємо існуючий) і календар на вибір (за замовчуванням primary) | Не змішуємо чужі списки, користувач може сховати календар у Google Calendar одним кліком. |

**Скоупи OAuth:** `https://www.googleapis.com/auth/tasks`, `https://www.googleapis.com/auth/calendar.events`, `https://www.googleapis.com/auth/calendar.calendarlist.readonly`. Повний `calendar` не беремо: він потрібен лише для створення нового календаря, замість цього даємо вибрати існуючий.

## 3. Передумови (поза кодом)

1. Google Cloud проєкт, увімкнути **Google Tasks API** та **Google Calendar API**.
2. OAuth consent screen (тип External, статус Testing, додати свій акаунт у test users). У статусі Testing згода живе 7 днів, після чого треба увійти знову. Для постійного використання без переавторизації: перевести у Production (скоупи `tasks` і `calendar.events` вважаються sensitive, Google покаже екран «неперевірений додаток», для особистого користування це прийнятно).
3. OAuth client ID типу **Android**: package `dev.maksym.todo` + SHA‑1 debug‑ключа **і** SHA‑1 ключа з `keystore.properties`. Без release‑відбитка синхронізація у релізній збірці не запуститься.
4. Secret у додатку не потрібен: Android‑клієнт його не має.

## 4. Зміни в архітектурі

### 4.1 Дані (Room 3 → 4)

`Task` отримує одну колонку:
- `updatedAt: Long` — виставляється у `TaskRepository` на кожному записі. Потрібна для виявлення локальних змін і для вирішення конфліктів. Міграція: `ALTER TABLE tasks ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0`, потім `UPDATE tasks SET updatedAt = createdAt`.

Нова сутність `task_links` (один рядок на задачу, яка колись синхронізувалась):

```
taskId            Long   PK, FK → tasks.id (без ON DELETE CASCADE: рядок живе як tombstone)
googleTaskId      String?
googleEtag        String?
googleUpdated     Long?   // `updated` з Google, мс
calendarEventId   String?
calendarEtag      String?
lastPushedAt      Long?   // updatedAt задачі, яку ми останньою успішно відправили
deletedLocally    Boolean // tombstone: задачу вже немає в tasks, треба видалити в Google
```

Нова сутність `sync_state` (один рядок): `accountEmail`, `taskListId`, `calendarId`, `calendarSyncToken`, `lastSyncAt`, `lastError`, прапорці `tasksEnabled`, `calendarEnabled`, `eventDurationMin` (за замовчуванням 30).

Задача **dirty**, якщо `updatedAt > lastPushedAt` або зв'язку ще немає.

### 4.2 Репозиторій

`TaskRepository` отримує четверту залежність `SyncRequester` (за аналогією з `WidgetUpdater`) і викликає `requestSync()` після кожного запису. `deleteTask` замість hard delete при наявному зв'язку ставить `deletedLocally = true` і видаляє рядок із `tasks`; без зв'язку поведінка не змінюється.

Додаються методи `applyRemoteUpsert(task, link)` і `applyRemoteDelete(taskId)`, які пишуть у БД, переплановують алярми та оновлюють віджет, але **не** викликають `requestSync()` і виставляють `lastPushedAt = updatedAt`, щоб зміни з Google не їхали назад у Google.

### 4.3 Новий пакет `sync`

```
sync/
  auth/GoogleAuth.kt            // signIn(activity), signOut(), suspend accessToken(): String?  (через AuthorizationClient)
  api/GoogleTasksApi.kt         // interface + KtorGoogleTasksApi: lists, tasks(list, updatedMin, pageToken), insert, patch, delete
  api/GoogleCalendarApi.kt      // interface + Ktor‑реалізація: calendarList, events(calendar, syncToken), insert, patch, delete
  api/Dto.kt                    // @Serializable моделі лише з потрібними полями
  TaskMapper.kt                 // Task ↔ Google Task, Task → Calendar Event (чисті функції)
  Reconciler.kt                 // (локальні, зв'язки, віддалені) → список дій; чиста функція, без Android
  SyncEngine.kt                 // виконує дії: API ↔ Repository, оновлює task_links / sync_state
  SyncWorker.kt                 // CoroutineWorker: бере токен, викликає SyncEngine, мапить помилки у retry/failure
  WorkManagerSyncRequester.kt   // enqueueUniqueWork("sync", REPLACE, delay 5s) + періодична робота
```

Чисті `TaskMapper` і `Reconciler` покривають основну логіку і тестуються звичайним JUnit без Robolectric, у тому ж стилі, що `TaskFilterTest`.

### 4.4 Мапінг полів

**Google Tasks**

| Локально | Google Task | Примітка |
|---|---|---|
| `title` | `title` | |
| `notes` | `notes` | |
| `isDone`, `completedAt` | `status` = `needsAction`/`completed`, `completed` | |
| `dueDate` (epoch day) | `due` як RFC3339 `YYYY-MM-DDT00:00:00.000Z` | API зберігає лише дату, час відкидає. Парсимо тільки `YYYY-MM-DD`, зону не застосовуємо. |
| `dueTime`, `reminderTime`, `reminderDate`, `priority` | — | Лишаються локальними. При оновленні з Google не чіпаємо. |
| — | `deleted = true` | Видаляємо локально (разом із алярмом). |
| — | `hidden = true` | «Очищено виконані» у Google: лишаємо в локальному архіві. |

**Google Calendar** (тільки для задач із `dueDate`; `isDone = false`)

| Локально | Event |
|---|---|
| `dueDate` + `dueTime` | `start.dateTime` = ця мить у поточній зоні, `end` = + `eventDurationMin` |
| `dueDate` без `dueTime` | подія на весь день (`start.date`/`end.date` = наступний день) |
| `signalDate`/`signalTime` | `reminders.useDefault=false`, `overrides=[{popup, minutes}]`, де `minutes` = різниця між стартом і сигналом, обрізана до 4 тижнів (ліміт API) |
| `title`, `notes` | `summary`, `description` |
| `id` | `extendedProperties.private.todoTaskId` — за цим полем знаходимо «свої» події після перевстановлення |
| `isDone = true` | подію видаляємо (налаштування: або лишаємо з префіксом «✓») |

### 4.5 Алгоритм одного прогону `SyncEngine.run()`

1. Токен через `GoogleAuth.accessToken()`; якщо `null` (згоду відкликали) → записати `lastError = NEEDS_SIGN_IN`, показати банер у списку, не повторювати.
2. **Pull Tasks:** `tasks.list(showDeleted=true, showHidden=true, showCompleted=true, updatedMin=lastSyncAt − 5 хв)` із пагінацією по `pageToken` (100 за сторінку).
3. **Reconcile** (чиста функція): для кожної пари (локальна задача, зв'язок, віддалена задача) видати одну з дій `PushCreate`, `PushUpdate`, `PushDelete`, `ApplyRemote`, `ApplyRemoteDelete`, `Noop`. Правила:
   - є лише локальна і вона не видалена → `PushCreate`;
   - є лише віддалена → `ApplyRemote` (створити локально);
   - tombstone → `PushDelete`;
   - обидві змінились (локальна dirty і `remote.updated > link.googleUpdated`) → перемагає пізніша за часом, при рівності Google;
   - змінилась одна → штовхаємо/застосовуємо її.
4. **Push Tasks:** виконуємо дії; на `412 Precondition Failed` (etag не збігся) перечитуємо задачу і повторюємо reconcile для неї; на `404` при update → створюємо заново.
5. **Calendar** (якщо увімкнено): для всіх задач із `dueDate` і змінами з кроку 3–4 → insert/patch/delete події; потім `events.list(syncToken)` для вибраного календаря і застосування змін дати/часу з Calendar назад у задачу (`410 Gone` → скинути `syncToken`, повний перелік ще раз). Події без `todoTaskId` ігноруємо.
6. Записати `lastSyncAt`, `calendarSyncToken`, очистити `lastError`.

Помилки: `401` → інвалідувати токен і одна повторна спроба; `429`/`5xx` → `Result.retry()` (WorkManager робить експоненційний backoff); `403 quota` → retry. Квота Tasks API 50 000 запитів/день, нам вистачить із запасом.

### 4.6 UI

- **Екран налаштувань** (новий, іконка шестірні в `TodoHeader` поруч з архівом; `Screen.SETTINGS` у `MainActivity`): рядок Google‑акаунта (увійти/вийти), перемикач «Google Tasks» + вибір списку, перемикач «Google Calendar» + вибір календаря + тривалість події, «Синхронізувати зараз», час останньої синхронізації та остання помилка.
- **Банер** у списку (поруч з `ExactAlarmBanner`), якщо потрібен повторний вхід.
- Віджет і `TaskSheet` не змінюються: вони читають Room.
- Першу синхронізацію запускаємо одразу після входу з прогрес‑індикатором у налаштуваннях.

### 4.7 Залежності та маніфест

Нові залежності (актуальні стабільні версії на момент реалізації):
`androidx.work:work-runtime-ktx`, `androidx.credentials:credentials`, `androidx.credentials:credentials-play-services-auth`, `com.google.android.libraries.identity.googleid:googleid`, `com.google.android.gms:play-services-auth`, `io.ktor:ktor-client-okhttp`, `io.ktor:ktor-client-content-negotiation`, `io.ktor:ktor-serialization-kotlinx-json`, плагін `kotlin("plugin.serialization")`, явно `androidx.datastore:datastore-preferences` (зараз приходить транзитивно через Glance).

Маніфест: `android.permission.INTERNET`. Для release — правила ProGuard для kotlinx.serialization‑моделей (`@Keep` або keep‑правила на `sync.api.*`).

## 5. Фази

**Фаза 0 — Фундамент (≈ 3–5 днів)**
Cloud‑проєкт і OAuth‑клієнти; `GoogleAuth`; екран налаштувань із входом/виходом; Ktor‑клієнт і DTO; `INTERNET`; міграція Room 3→4 (`updatedAt`, `task_links`, `sync_state`); `SyncRequester` у `TaskRepository` (поки no‑op).
Готово, коли: вхід працює на debug і release, список Google Tasks читається і друкується в лог.

**Фаза 1 — Google Tasks двосторонньо (≈ 1.5–2 тижні)**
`TaskMapper`, `Reconciler` з юніт‑тестами, `SyncEngine`, `SyncWorker`, WorkManager‑розклад, tombstone‑видалення, `applyRemote*`, банер «потрібен вхід», вибір списку.
Готово, коли: створення/зміна/виконання/видалення в будь‑якому з двох місць з'являється в іншому ≤ 15 хв без відкриття додатка; після виконання з Google алярм скасовано і віджет оновлено; тести Reconciler покривають усі гілки конфліктів.

**Фаза 2 — Calendar: push (≈ 1 тиждень)**
Вибір календаря, створення/оновлення/видалення подій, нагадування Calendar, поведінка при виконанні.
Готово, коли: задача з часом видна як подія в Google Calendar, зміна часу в додатку переносить подію, виконання прибирає її.

**Фаза 3 — Calendar: pull та шліфування (≈ 1 тиждень)**
`syncToken`, перенесення зміненого в Calendar часу назад у задачу; відновлення зв'язків після перевстановлення за `todoTaskId` / `googleTaskId`; обробка зміни акаунта (вихід → очистити `task_links` і `sync_state`, задачі лишити); ручна «Синхронізувати зараз»; індикатор у налаштуваннях.

## 6. Тестування

- **JUnit, без Android:** `TaskMapperTest` (дата‑тільки `due`, зони, межі нагадувань), `ReconcilerTest` (таблиця випадків: створено тут / там / обидва змінені / видалено тут / видалено там / hidden).
- **Robolectric:** `SyncEngineTest` з `FakeGoogleTasksApi`/`FakeGoogleCalendarApi` (у стилі наявних `FakeTaskDao`, `FakeReminderScheduler`): перевіряє, що після `ApplyRemote` алярм переплановано, віджет оновлено і `requestSync()` **не** викликано (захист від циклу). `TaskRepositoryTest` доповнити tombstone‑видаленням і `updatedAt`.
- **Міграція:** тест 3→4 через `MigrationTestHelper` і схему `schemas/.../4.json`.
- **Ручний чекліст:** офлайн‑зміни → онлайн; виконання з Google Tasks на вебі; переведення годинника; відкликання доступу в акаунті Google; перевстановлення додатка.

## 7. Ризики та що з ними робимо

- **Testing‑статус consent screen (7 днів).** Переводимо проєкт у Production перед щоденним використанням; банер «потрібен вхід» як страховка.
- **Google Tasks не має часу та пріоритету.** Задокументовано в налаштуваннях: «У Google Tasks синхронізуються назва, нотатки, дата і статус». Пріоритет і час нагадування живуть локально і не губляться при оновленні з Google.
- **Петля синхронізації** (локальна зміна → Google → назад → знову push). Захист: `applyRemote*` виставляє `lastPushedAt = updatedAt`; тест у Robolectric.
- **Дублікати після перевстановлення.** Відновлення зв'язків за `todoTaskId` у Calendar; для Tasks — імпорт усього списку як нових задач (локальна БД після перевстановлення порожня, тому дублікатів не буде).
- **Батарея/трафік.** Періодична робота лише з умовою мережі, інкрементальні запити (`updatedMin`, `syncToken`), одноразова робота після змін із 5‑секундним debounce.
- **Release‑підпис.** SHA‑1 release‑ключа має бути в OAuth‑клієнті до першого релізу; додати в README крок `keytool -list -v`.

## 8. Відкриті питання для рішення перед Фазою 2

1. Виконана задача в Calendar: видаляти подію чи лишати з «✓»? (пропозиція: видаляти, перемикач у налаштуваннях)
2. Чи виставляти нагадування Calendar, якщо в задачі є власний алярм? Можливе подвійне сповіщення. (пропозиція: за замовчуванням не виставляти, перемикач)
3. Чи потрібна синхронізація задач без дати в Calendar? (пропозиція: ні, їх достатньо в Tasks)
