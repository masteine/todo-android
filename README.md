# Todo Android

Todo Android — застосунок для завдань і нагадувань на Android 11 і новіших версіях. Завдання можна додавати голосом або з віджета й упорядковувати окремо на кожній вкладці. Через кнопку Google Календаря можна надати доступ і вибрати календар для двосторонньої синхронізації активних завдань із датою.

## Встановлення

Завантажте останній APK зі [сторінки Todo Android](https://masteine.github.io/todo-android/) та відкрийте його на телефоні. Якщо Android попросить дозвіл на встановлення з цього джерела, надайте його для застосунку, з якого відкриваєте APK. Попередні версії також доступні в [GitHub Releases](https://github.com/masteine/todo-android/releases).

## Локальна збірка

Потрібні JDK 17, Android SDK 36 і Build Tools 36.0.0. Відкрийте проєкт в Android Studio або виконайте команду з кореня репозиторію.

```sh
./gradlew :app:assembleDebug
```

APK буде в `app/build/outputs/apk/debug/app-debug.apk`. Для підписаної збірки налаштуйте локальний `keystore.properties` з полями `storeFile`, `storePassword`, `keyAlias` і `keyPassword`, а потім запустіть `./gradlew :app:assembleRelease`.

## Випуск версії

1. Оновіть `versionName` і `versionCode` в [app/build.gradle.kts](app/build.gradle.kts). Для оновлень використовуйте той самий ключ підпису й більший `versionCode`.
2. Додайте до [CHANGELOG.md](CHANGELOG.md) розділ `## vX.Y.Z` з описом змін українською. Номер у заголовку має відповідати `versionName`.
3. Надішліть коміт на `master`, потім створіть і надішліть тег відповідної версії. Наприклад, для `versionName = "1.0.0"`.

   ```sh
   git tag -a v1.0.0 -m "Todo Android v1.0.0"
   git push origin v1.0.0
   ```

4. Відкрийте чернетку в [GitHub Releases](https://github.com/masteine/todo-android/releases), перевірте опис та APK і натисніть **Publish release**.

[Workflow релізу](.github/workflows/android-release.yml) використовує `ANDROID_RELEASE_KEYSTORE_BASE64`, `ANDROID_RELEASE_STORE_PASSWORD`, `ANDROID_RELEASE_KEY_ALIAS` і `ANDROID_RELEASE_KEY_PASSWORD` з **Settings → Secrets and variables → Actions**. Зберігайте ключ підпису й паролі в секретах GitHub та локально поза Git.
