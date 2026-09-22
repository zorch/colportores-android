# Google Play listing — FACTS

Everything here is ready to paste into Play Console. Assets were generated from the app itself
(`store/screenshots/` come from the emulator with the demo seeder, in English and Spanish).

- `icon-512.png` — app icon, 512×512 (Store listing → App icon)
- `feature-graphic-en.png` / `feature-graphic-es.png` — 1024×500 (Store listing → Feature graphic)
- `screenshots/en/`, `screenshots/es/` — 6 phone screenshots each, 1080×2400
- `screenshots/tablet-7/{en,es}/` — 6 each, 1080×1920 (7-inch tablet, 9:16)
- `screenshots/tablet-10/{en,es}/` — 6 each, 1440×2560 (10-inch tablet, 9:16);
  both made by `tablet-screenshots.sh` on the emulator with the demo seeder

## Store listing — English (default)

**App name:** FACTS

**Short description** (80 characters max)
> Daily reports, team dashboard and live map for canvassing programs.

**Full description**
> FACTS is the field companion for members of door-to-door literature canvassing programs.
>
> Students file the day's donations in seconds, record the books they delivered, and can share their
> location with their own program so leaders know where to pick them up.
>
> Leaders and directors get the program at a glance: the dashboard, the daily report by van, the
> review queue, a live map of the team, and the whole back office in Manage — members and
> invitations, applications, scholarships and pay, advances, bank deposits, budget, books and
> inventory, vans, flights, rentals, online orders and analytics.
>
> What you can do
> • Students: file and correct the daily report, add the books delivered, see your totals, your
>   scholarship and your calendar
> • Leaders and directors: dashboard, daily report by van, accept or deny reports, live map with
>   today's route and one-tap calling
> • Manage the program from your phone: members, invitations, applications, pay, advances,
>   inventory, vans, logistics and analytics
> • Location sharing is opt-in and always visible: turn it on from the Location screen and off from
>   the same switch or the notification
> • English and Spanish, following your phone's language
>
> Accounts are issued by program directors on facts.software — there is no sign-up in the app.
> Budgets and expense entry, final reports and conference settings stay on the web.

## Store listing — Español

**Nombre:** FACTS

**Descripción corta**
> Reportes diarios, panel del equipo y mapa en vivo para programas de colportaje.

**Descripción completa**
> FACTS es la app de campo para quienes participan en programas de colportaje.
>
> Los estudiantes registran las donaciones del día en segundos, anotan los libros que entregaron y
> pueden compartir su ubicación con su propio programa para que los líderes sepan dónde recogerlos.
>
> Líderes y directores ven el programa completo: el panel, el reporte diario por van, la cola de
> revisión, el mapa en vivo del equipo y toda la gestión desde Gestión — miembros e invitaciones,
> solicitudes, becas y pagos, anticipos, depósitos bancarios, presupuesto, libros e inventario,
> vans, vuelos, rentas, pedidos online y analíticas.
>
> Qué puedes hacer
> • Estudiantes: registrar y corregir el reporte diario, agregar los libros entregados, ver tus
>   totales, tu beca y tu calendario
> • Líderes y directores: panel, reporte diario por van, aceptar o negar reportes, mapa en vivo con
>   la ruta del día y llamada con un toque
> • Gestionar el programa desde el teléfono: miembros, invitaciones, solicitudes, pagos, anticipos,
>   inventario, vans, logística y analíticas
> • Compartir la ubicación es opcional y siempre visible: se enciende en la pantalla Ubicación y se
>   apaga desde el mismo interruptor o desde la notificación
> • Inglés y español, según el idioma del teléfono
>
> Las cuentas las crea el director del programa en facts.software: la app no tiene registro.
> La captura de presupuestos y gastos, los reportes finales y la configuración siguen en la web.

## App content answers

**App access** → "All or some functionality is restricted". Use the review accounts that
`php artisan review:demo-accounts` creates on production, in their own "FACTS App Review"
conference (no real data is visible): `appreview.director@`, `appreview.leader@`,
`appreview.student@` and `appreview.delete@facts.software` (the last one is for trying
Account → Delete account). Running the command again with the same `--password` restores them.

**Ads** → No.

**Content rating** → "All other app types"; no objectionable content. Answer **Yes** to "users can
interact" (leaders review members' reports) and to "shares the user's current location with other
users" (the live map) → "Everyone" with those two descriptors.

**Target audience** → 18+ (program members are adults).

**Advertising ID** → No (the merged manifest has no `AD_ID` permission).

**Data safety**

| Data | Collected | Shared | Required | Purpose |
|---|---|---|---|---|
| Precise location | Yes | No | Optional (feature) | App functionality — shows the member on their program's live map |
| Email address | Yes | No | Required | Account management, app functionality |
| Name, phone number, address | Yes | No | Optional | Account management |
| Photos (profile photo) | Yes | No | Optional | App functionality |
| User payment info (bank for scholarship payouts, Profile) | Yes | No | Optional | Account management |
| Other financial info (donations recorded) | Yes | No | Required | App functionality |
| Device or other IDs (push token) | Yes | No | Required | App functionality (notifications) |

All data is encrypted in transit. There is no sign-up in the app (directors issue accounts). Members
delete their own account in the app (Account → Delete account, confirmed with the password), or ask
by email to the address on `/privacy`. Deletion removes the profile, bank details, photo, locations,
sessions and push tokens; donation reports stay with the program, anonymised. Location points are deleted after 90
days (`locations:prune`).

**Foreground service (location)** declaration
> FACTS uses a location foreground service only after the member turns on "Share my location". While
> it is on, the program's leaders and directors can see the member on a live map for pick-ups and
> safety. A persistent notification stays visible the whole time and stopping is one tap away, from
> the app or the notification. The app does not request background location access.

Attach a short screen recording of: Location screen → disclosure dialog → system permission →
notification visible → tapping Stop.

## Still needed (not in this repo)

- `https://facts.software/privacy` is live; set `PRIVACY_CONTACT_EMAIL` on the server, or it shows
  the mail sender address as the privacy contact.
- Production demo accounts for review (a student and a leader with 1–2 weeks of reports).
- Add the upload and Play App Signing SHA-1 fingerprints to the Google Maps key, or the store build
  shows a blank live map.

The developer account is an organization account, so the 12-testers / 14-days closed test does not
apply: a closed or internal test is optional before production.
