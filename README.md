# FACTS for Android

Native Kotlin / Jetpack Compose companion to [facts.software](https://facts.software) for canvassing programs, at
feature parity with the iOS app (`../colportores-ios`): students file daily donation reports and share their location
in the field; leaders and directors get the dashboard, the daily report, the review queue, the live map and
**Manage** in four sections — Team (members, invitations, applications, conference users), Money (donations,
scholarships & pay, advances, bank deposits, budget, student accounts, program advances), Program (settings, books &
inventory, vans, analytics) and Logistics (flights, van rentals, online orders). Everyone gets a profile photo, the full web profile,
their calendar and (when the director publishes it) their own scholarship under **Account**.

- **API contract:** `../colportores/docs/MOBILE_API.md` · **Plan, Google Play checklist:** `../colportores/docs/MOBILE_APPS_PLAN.md` §4
- minSdk 26, target/compile SDK 37. Compose + Material 3, Navigation-Compose, ViewModel + StateFlow, Retrofit + OkHttp +
  kotlinx.serialization, Play Services Location, Maps Compose, Room (GPS queue only). No DI framework: see `AppContainer`.

## Run it

```bash
# 1. API with demo data (never touches the real database) — from ../colportores
DB_DATABASE=colportores_testing php artisan migrate:fresh --seeder=MobileDemoSeeder
MAIL_MAILER=log DB_DATABASE=colportores_testing php artisan serve --no-reload --host=0.0.0.0
# MAIL_MAILER=log: the local .env uses Resend, and trying Manage › Invitations would send real emails.

# 2. App (JDK 17+; local.properties needs sdk.dir)
./gradlew :app:installDebug        # Debug talks to http://10.0.2.2:8000 (the emulator's host), Release to https://facts.software
```
Demo logins: `student@demo.test`, `leader@demo.test`, `director@demo.test` — password `password`.
`student3@demo.test` is in the conference but not in the program: she shows up in Manage › Members › Add people.

**Google Maps key (Live map):** add `MAPS_API_KEY=...` to `local.properties` (or the environment). The key needs
"Maps SDK for Android" enabled; restrict it to package `software.facts.app` + your signing SHA-1. Without a key the
Live map loads its data but draws a blank map.

**Push notifications (FCM):** download `google-services.json` from the Firebase console (Add app → Android, package
`software.facts.app`) into `app/`. It is safe to commit: it identifies the Firebase project, it is not a credential (the
server's service-account key is the secret, and it lives only on the server — see `../colportores/docs/MOBILE_PUSH_SETUP.md`).
Without the file the app builds and runs the same; it just never registers for push.

To run on a phone against your computer, change `API_BASE_URL` for debug in `app/build.gradle.kts` and allow that host
in `app/src/debug/res/xml/network_security_config.xml` (cleartext is only ever allowed in debug, and only to listed hosts).

## Tests

```bash
./gradlew :app:testDebugUnitTest
```
`ApiDecodingTest` pins the JSON shapes the app depends on, with the same payloads as `FactsTests/APIDecodingTests.swift`;
their counterpart in the backend is `tests/Feature/MobileApiTest.php`.

## Scripted launches (debug only) — handy for Play Store screenshots

```bash
adb shell am start -n software.facts.app/.MainActivity \
  --es facts_email leader@demo.test --es facts_password password --ei facts_tab 2
adb exec-out screencap -p > map.png
```
For managers tab 3 is Manage; add `--es facts_screen <screen>` to open one of its screens (`members`, `invitations`,
`applications`, `users`, `donations`, `scholarships`, `advances`, `bank`, `budget`, `accounts`, `program-advances`,
`program`, `books`, `vans`, `analytics`, `flights`, `rentals`, `online-orders`) or an Account
one (`account/profile`, `account/calendar`, `account/scholarship`).

## Release

Create an upload keystore once and describe it in `keystore.properties` (git-ignored) at the repo root:

```properties
storeFile=upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```
```bash
keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
./gradlew :app:bundleRelease       # app/build/outputs/bundle/release/app-release.aab, R8-minified
```
Without `keystore.properties` the release artifacts are built unsigned.

## Verifying against the demo seeder

Handy while developing (nothing here touches real data):

```bash
adb shell cmd uimode night yes              # dark mode
adb shell settings put system font_scale 1.5
adb shell cmd connectivity airplane-mode enable   # offline: the GPS queue grows, the screen shows the count
adb emu geo fix <lng> <lat>                 # a GPS fix; ~20 s apart is what the app keeps
```
A scripted launch always signs in from scratch, so use plain `am start -n software.facts.app/.MainActivity` when you
want to keep the session (for example to read the queue while offline).

## Layout

```
app/src/main/java/software/facts/app/
  FactsApp, MainActivity, MainTabs   entry point, AppContainer, tabs per role
  core/      ApiClient (Retrofit, Bearer, 401 → sign out), Models (the contract), TokenStore (Keystore), Format
  session/   SessionViewModel: Loading / SignedOut / Unreachable / SignedIn(user)
  push/      PushRegistrar (token ↔ server), FactsMessagingService (foreground pushes), DeepLink (`screen` → route)
  location/  LocationService (foreground service), LocationTracker (protocol), PingQueue (Room)
  feature/   login, today (+DailyForm, BooksForm), reports, dashboard, dailyreport (+Pending), livemap, location, account,
             manage (hub + one file per screen), account (+Avatar, Profile, Calendar, MyScholarship, Programs)
  ui/        theme and the shared pieces: Loadable, Section rows, StatTile, BarChart, FormDialog / SubmitForm,
             CrudScreen (list → tap to edit → delete → "+"), pickers
```

Design notes worth knowing before changing things:
- Everything the API returns is scoped to the user's **current program**; `MainActivity` wraps the tabs in
  `key(currentProgram.id)`, so switching programs rebuilds every screen and its ViewModels.
- Location sharing is a **server-side switch** (the web shows it too). The phone only tracks while it is on, from a
  foreground service of type `location` with a persistent notification, started from the UI. That is why "while in use"
  permission is enough: **do not add `ACCESS_BACKGROUND_LOCATION`** (it triggers Play's special review) and keep the
  prominent disclosure that precedes the system permission dialog.
- Queue protocol (same as iOS): fixes ≤ 100 m accuracy, ≥ 20 s apart → Room → batches of ≤ 200 every ≥ 60 s → removed
  only on 2xx → **409 stops tracking and drops the queue** → opting out drops the queue first and then tells the server
  (if that call fails offline, the opt-out is retried before the server's switch is trusted again) → 1000-point cap.
- The service stops itself; `LocationTracker.stop()` never calls `stopService()`, because stopping a service whose
  `startForegroundService()` is still pending crashes the app.
- Manage forms all go through `SubmitForm` (iOS: `FormSubmitter`): Save disabled while saving or invalid → the server's
  message on failure → close and reload the originating list on success. Scholarship numbers are **display only**: they
  come from the server's `ScholarshipCalculator`; never recompute them in the app.
- Verified in dark mode and at a 1.5x font scale; the live map loads `res/raw/map_style_dark.json` at night and
  `StatusColors` lightens its tones there. Tab labels stay on one line so a long word does not break mid-word.
- English and Spanish, following the phone's language (Android 13+ also offers a per-app picker, via
  `res/xml/locales_config.xml`). No literal strings in composables: every word lives in `values/strings.xml` and
  `values-es/strings.xml`, and `StringsTest` fails the build if a string is missing from one file or loses an argument.
  The Spanish wording comes from the iOS catalog (`../colportores-ios/Facts/Resources/Localizable.xcstrings`) — use it
  as the glossary so both apps say Gestión, Reporte diario, Beca, Anticipo, Van, Almacén… Server error messages stay in
  English on both platforms.
- Values the server sends as keys (role, payment method, status) are words only in the UI: `Role.labelRes`,
  `PaymentMethod.labelRes` and the helpers in `ui/Labels.kt`. A key this version does not know is shown as it arrived.
- Push: verified end to end against the real Firebase project — a denied report reaches the student, a new report
  reaches the directors, and tapping either opens the right screen. The `updates` channel is IMPORTANCE_HIGH so a
  notice shows as a banner, as it does on iOS; the importance of a channel is fixed once it exists, so changing it
  later only affects fresh installs. The token is sent to `POST /devices` after sign-in, on every launch with a session and in `onNewToken`, and
  removed with `DELETE /devices/{token}` *before* the logout request. The notification permission is asked once, after
  signing in. A push carries `data.screen`; `DeepLink.route` maps it to a screen per role and ignores the ones that do
  not apply. Try a tap without Firebase: `adb shell am start -n software.facts.app/.MainActivity --es screen calendar`.
- Most Manage lists are one `CrudScreen`: give it the load, the row, the delete call and the form. Budget and Student
  accounts are read-only on purpose (entered on the web): do not add create buttons there.
- `EmptyState` fills a screen and scrolls (so pull-to-refresh works); inside a screen that already scrolls use
  `EmptyMessage`, because nesting one scrollable in another crashes Compose.
- The profile photo uses the system Photo Picker (`PickVisualMedia`), which needs no permission: do not add
  `READ_MEDIA_IMAGES`. The image is reduced to 1024 px JPEG before upload.
- Locally, profile photos only display if the API stores them on the public disk: start `artisan serve` with
  `FILESYSTEM_DISK=public` (and run `php artisan storage:link` once). A local Laravel calls itself `localhost`;
  `ApiClient.resolveImageUrl` points those URLs back at the API host so an emulator can load them.
- No `BOOT_COMPLETED` in v1 (iOS does not survive a reboot either): tracking resumes the next time the app is opened.
  Aggressive OEM battery savers can kill the service — the notification disappears when that happens.
