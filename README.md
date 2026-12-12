# SportMate Android App

Native Android app using Java, XML Views, MVVM, LiveData, Navigation Component, RecyclerView, Hilt, Retrofit, and OkHttp. No Kotlin or Compose is used.

## Requirements

- JDK 17
- Android SDK Platform 36 and Android SDK Build Tools installed
- Android SDK Platform Tools (includes `adb`)
- Gradle Wrapper (included)

Android Studio is not required for daily development; install the SDK command-line tools and accept SDK licenses with `sdkmanager --licenses`.

## Architecture

Package `com.sportmate.app`:

```text
di/                      Hilt modules: NetworkModule (Gson, OkHttp, Retrofit, APIs), DataModule (bindings)
data/
  local/                 TokenStorage + SharedPreferences implementation
  remote/
    api/                 Retrofit interfaces, one per backend resource
    dto/                 Request/response DTOs matching the backend's snake_case JSON
    interceptor/         AuthInterceptor (adds the Bearer token)
    mapper/              DTO -> domain model mapping
    ApiCallExecutor      Runs calls, maps results, converts failures to AppError
    ApiErrorParser       Reads backend ProblemDetails error bodies
  repository/            Repository implementations
domain/
  common/                AppError, ResultCallback, Cancellable
  model/                 Domain models used by the UI (never DTOs)
  repository/            Repository interfaces
presentation/
  common/                UiState, Event, UiText, ErrorMessages, FormState, FormViews, UserInputRules
  session/               SessionManager (app-wide AuthState), SessionViewModel
  splash/ auth/ home/    One package per feature: Fragment + ViewModel
  profile/               Account details and sport profiles
  courts/                Court discovery: list and detail
  booking/               Slot grid, summary, booking detail (mock payment, cancel), my bookings
  playrequest/           Find players: discover, hosted and joined lists, detail, create, edit
  management/            Court management for Admin and CourtOwner: venues, court units, prices by time, hours, bookings, photos and videos
  media/                 ImageLoader, photo galleries, full-screen photo viewer
```

Flow: Fragment -> ViewModel (LiveData) -> repository interface -> Retrofit. Fragments and ViewModels never call Retrofit directly.

Authentication: `SessionManager` holds the single `AuthState` (loading, unauthenticated, authenticated, error). At startup it validates a stored access token with `GET /api/v1/users/me`; a 401 clears the tokens. `MainActivity` is the only place that switches between `auth_nav_graph` (Welcome, Login, Register) and `main_nav_graph`, and both switches clear the back stack. Registering does not sign in (the backend returns no tokens), so it leads to Login. Logging out clears local tokens immediately and asks the backend to revoke the refresh token best-effort.

Guests (not signed in): Welcome leads with a large "Find a court and book" button (the venue list in booking mode), then "Find games to join"; Log in and Create account sit below. Guests browse with the same fragments as signed-in users, placed in `auth_nav_graph` under their own destination ids (`guestCourtsFragment`, `guestBookCourtFragment`, `guestBookingSummaryFragment`, `guestPlayRequestsFragment`, ...) with the same action ids, so the fragment code is shared; the backend serves those reads without a token (`/sports`, `/discovery/courts/**`, `GET /play-requests` and `GET /play-requests/{id}`). A guest picks a venue, a court and free slots and sees the summary with the price; "Log in to book" (or "Create account and book") keeps the choice in `PendingBooking` (in memory) and opens Login or Register. Once the session is authenticated, `MainActivity` switches to the main flow and reopens the summary above Home to confirm. Going back from Login to the summary, or to Welcome, drops the kept choice. Guests see every open or full play request (no skill matching); joining or creating one asks them to log in. `GuestMode.isGuest` reads the session's `AuthState`.

Slot grid: the choice is a list of bookings (court unit, day, times), kept while the user moves between days and sports, so several courts, times and days at one venue are booked together (at most 20). Tapping a chosen slot shrinks or removes its booking; tapping further on the last tapped court extends it; any other free slot starts a new one. Days with a choice get a dot in the date strip. A reloaded grid drops choices whose slots were taken meanwhile (Snackbar). The grid keeps its scroll position across days. The summary lists every booking with the estimated total; one booking is created with `POST /bookings` and opened as before, several with `POST /bookings/batch` (all or nothing) and are then paid together with "Pay all", which goes to My bookings.

Profile (Home → My profile): shows email, role and account status read-only and edits display name and phone (`GET`/`PUT /api/v1/users/me`; an empty phone clears it). The sport list (`GET /api/v1/users/me/sports`) adds or changes a skill level with `PUT /api/v1/users/me/sports/{sportId}` and removes with `DELETE` on the same path; sports that can be added come from `GET /api/v1/sports` (active sports only). Client-side validation mirrors the backend's rules; the backend stays authoritative.

Venues and courts: a backend "court" is a **venue** (address, time zone, operating hours) and holds **court units**, the physical courts that are booked, each with its own name ("Court 1"), one sport and its own prices. The UI says "Venue" for the first and "Court" for the second; the code keeps `Court` for the venue and `CourtUnit` for the bookable court.

Venues (Home → Explore venues → venue): lists active venues with the sports of their courts (`GET /api/v1/discovery/courts`, filtered by sport with `?sport_id=` when a sport chip is chosen) and shows a venue's details, its courts (name, sport, hourly price or price range) and weekly operating hours (`GET /api/v1/discovery/courts/{courtId}`, `.../units`, `.../operating-hours`). The detail screen loads the venue by id and each section loads, fails and retries on its own; an inactive or unknown venue shows "Venue not found". Operating hours are the court's local wall-clock times, displayed exactly as the backend sends them (Sunday first, days without periods shown as Closed) and never converted to the device time zone.

Booking (Home → Book a court, the featured card → venue list → slot grid, or Venue detail → Book court → slot grid; then Summary → Booking): Book court first lists every venue with the same sport filter chips as Venues; tapping a venue opens its slot grid, starting with the filtered sport. The grid (`GET /api/v1/discovery/courts/{courtId}/availability?sport_id=&date=`) has one row per active court unit of the chosen sport, labelled with its name, and one column per 30-minute slot of the chosen day, in the venue's local time. Chips with the venue's sports (from its court units) and a strip of the next 14 days choose what is shown. Slots are free, booked or unavailable (outside opening hours or already started) as the backend reports them. The user taps free slots next to each other on one court unit; bookings of different court units never conflict. The bar shows the time range and its total, the sum of each slot's price (half its hourly price) rounded once, like the backend. Next opens the summary (venue, court name, sport) with the court unit, date and venue-local start and end times; they are converted to instants with the venue's IANA time zone, never the phone's, and sent to `POST /api/v1/bookings`. The summary's estimate uses the same per-slot rule with the court unit's price periods; the booking then shows the backend's `total_price`. A new booking is Pending; the booking screen offers the mock payment (`POST /api/v1/bookings/{id}/pay`, no real payment) and cancellation (`POST /api/v1/bookings/{id}/cancel`). Once the booking exists the grid and summary are removed from the back stack, so Back returns to where booking started. My bookings (Home) lists `GET /api/v1/bookings/me`. The hold expiry is shown as the backend reports it; the app never decides whether a booking is still valid. The grid can be out of date (Refresh reloads it); the backend is authoritative, and a 409 conflict asks the user to choose another time.

Play requests (Home → Find players): a host looks for additional players for a sport, time and place (business rules section 12). The list has three tabs. Discover (`GET /api/v1/play-requests`) shows Open and Full requests the backend finds the user eligible for, filtered by sport, start date, and a latitude/longitude/radius (all three or none, radius at most 100 km), 20 per page with Load more. Hosted (`.../me`) and Joined (`.../me/participations`) list the user's own requests and the ones they asked to join. Create (`POST /api/v1/play-requests`) offers only active sports in the user's profile; the times are chosen on the device and sent as whole-minute UTC instants, and the coordinates are typed as decimal degrees (at most 6 decimals). The detail screen (`GET .../{id}`) shows the host by display name and skill level and the accepted count. A player can ask to join an Open request (`POST .../{id}/participants`) and withdraw (`POST .../{id}/withdraw`); a rejected or withdrawn player can ask again. Only the host sees the join requests (`GET .../{id}/participants`), accepts or rejects them (`POST .../{id}/participants/{participantId}/accept` or `/reject`), and cancels or completes the request (`POST .../{id}/cancel`, `/complete`). The app treats a request as the user's own when the backend returns its coordinates, which it does for the host only. After each action the request is reloaded, so status changes such as Full are always the backend's.

Editing (Play request detail → Edit, host only, Open or Full requests): `PUT /api/v1/play-requests/{id}` replaces every editable field, so the app always sends the full set and sends unchanged values exactly as the backend returned them. Until anyone asks to join, everything can be changed: sport (the request's own, or another active sport in the host's profile), title, times, spots, coordinates and skill range. A new start time must be in the future only when one of these details changes. Once any participant record exists (pending, accepted, rejected or withdrawn), these details are locked: the form disables them, shows why, and sends the backend's values unchanged; only the description and location name can change. If someone asks to join while the host is editing, the backend rejects the change with 409; the app shows the reason and reloads the form in its locked state. The rules are in `EditPlayRequestViewModel`; the backend stays authoritative.

Court management (Home → Manage courts, shown to Admin and CourtOwner only): the role only decides what the app offers; the backend checks the role and court ownership on every call. The list (`GET /api/v1/courts`) shows every court to an Admin and the assigned courts to a CourtOwner, inactive ones included. An Admin creates a court (`POST /api/v1/courts`) and picks its owner from the assignable users (`GET /api/v1/court-owners`: active users with the CourtOwner role); the creating Admin does not become the owner. The court screen shows the details and edits them on a form (`PUT /api/v1/courts/{id}`): a CourtOwner can change every field including whether the court accepts online bookings; only an Admin sees the owner picker and can reassign the court, and if the current owner is no longer assignable the picker offers to keep them. Courts (court units) are added with a name, one active sport (a venue may have several courts of one sport), an hourly price and currency (`POST .../units`; a name already used at the venue, case ignored, is rejected with 409) and edited: renamed, repriced, opened or closed for booking (`PUT .../units/{courtUnitId}`); the sport of a court unit never changes, and one whose sport became inactive cannot be reopened. Each court unit's "Prices by time" screen lists, adds, edits and deletes its price periods (`GET`/`POST`/`PUT`/`DELETE .../units/{courtUnitId}/price-periods`): a weekday, a venue-local time range on the hour or half hour, and an hourly price; times no period covers cost the court unit's default price, and overlapping periods are rejected by the backend with its message shown. Weekly periods are added, edited and deleted (`POST`/`PUT`/`DELETE .../operating-hours`) as court-local `HH:mm` times on the hour or half hour; overlaps are rejected by the backend with 409 and its message is shown. Bookings (`GET /api/v1/courts/{id}/bookings`) can be cancelled before they start (`POST /api/v1/bookings/{id}/cancel`) and confirmed bookings marked completed or no-show after they end (`.../complete`, `.../no-show`); actions are offered by status and the backend's time rules decide. After every change the affected list is reloaded from the backend.

Photos and videos: discovery returns each venue's `media` (of the venue itself) and each court unit's `media`, in display order. The venue list shows the venue's first item as a cover on its card; the venue screen shows a gallery of the venue and a strip under each court that has photos. A photo opens full screen with its caption and credit; a video (a YouTube link) opens in the YouTube app or the browser. An uploaded photo's URL is relative (`/api/v1/media/{key}`) and is resolved against the API base URL; seeded photos are absolute Pexels URLs. `ImageLoader` downloads with its own OkHttp client that has no auth interceptor (no token is ever sent with a photo), caches on disk (50 MB) and in memory, scales photos down to the width shown, and shows a recycled row only the photo it last asked for; no image library is added. Managers (Manage courts → venue → Photos and videos) list the venue's and its courts' media (`GET /api/v1/courts/{id}/media`), add a photo from the system photo picker (`POST .../media`, multipart `file`, optional `court_unit_id` and `caption`; streamed from the picker, at most 5 MB, checked before sending when the size is known), add a YouTube link (`POST .../media/videos`), show an item first (`POST .../media/{mediaId}/move-first`; the venue's first is its cover) and delete it (`DELETE .../media/{mediaId}`). The backend's reasons (wrong file type, too large, not a YouTube link, over the 20 per venue or 10 per court limit) are shown as is.

Tokens are stored in app-private SharedPreferences and excluded from backup and device transfer. Network logging is debug-only at `BASIC` level (request line and status, no headers or bodies); do not raise it to `BODY`, which would log passwords and tokens. When the backend answers 401, `TokenAuthenticator` refreshes the access token with `POST /api/v1/auth/refresh` and retries the request once. Refreshes are serialized in `TokenRefresher`, so concurrent 401s share one refresh: the backend rotates refresh tokens and revokes every session when one is reused. If the refresh token is rejected, the tokens are cleared and `SessionManager` signs out; on a network or server error the tokens are kept. The refresh call uses its own OkHttp client with no authenticator.

## Design system

Everything visual lives in `res/values/themes.xml` (colour roles, type scale, shapes and component styles) and `res/values/colors.xml`; layouts reference these styles instead of raw values.

- **Palette "night court"**: deep court green (`sm_court`) for structure and filled buttons, volt lime (`sm_volt`) for the main action on dark surfaces, ball orange (`sm_orange`) as a highlight. Splash, Welcome and the Home header use the dark gradient `bg_hero`; `MainActivity` switches the status bar to light icons on those screens.
- **Type**: Barlow for text and Barlow Condensed for headlines, bundled in `res/font` (SIL Open Font License, see `licenses/OFL-Barlow.txt`).
- **Components**: pill buttons (`Widget.SportMate.Button`, `.Tonal`, `.Outlined`, `.Volt`), flat outlined cards with 24dp corners (`Widget.SportMate.Card`), rounded text fields and spinners, status pills (`Widget.SportMate.Pill`), icon badges (`Widget.SportMate.IconBadge`) and info rows with a small leading icon (`Widget.SportMate.InfoRow`).
- **Icons**: Material Symbols Rounded (Apache License 2.0) as vector drawables in `res/drawable/ic_*`. Each seeded sport has its own icon (`ic_sport_<slug>`; table tennis is drawn to match), chosen by slug in `SportIcons`; a sport without one gets the generic `ic_sports`. The brand mark is `ic_brand_mark` (a sprinting player).
- **Hero art**: `art_sport_pattern` draws running-track lanes and faint balls from several sports over the dark hero screens, so no single sport stands for the app.

## Build

From this directory in PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

Run unit tests and lint with `.\gradlew.bat testDebugUnitTest lintDebug`.

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. The backend URL is `BuildConfig.API_BASE_URL`, set from the `sportmateApiBaseUrl` Gradle property (default `http://localhost:5000/`):

| Target | URL |
|---|---|
| Physical phone over USB with `adb reverse` | `http://localhost:5000/` (default) |
| Android emulator | `http://10.0.2.2:5000/` |
| Physical phone on the same Wi-Fi | `http://<computer-lan-ip>:5000/` |

Pass it per build, or set it once for your machine in `%USERPROFILE%\.gradle\gradle.properties` (outside the repository, so personal addresses are never committed):

```powershell
.\gradlew.bat assembleDebug -PsportmateApiBaseUrl=http://10.0.2.2:5000/
```

```properties
# %USERPROFILE%\.gradle\gradle.properties
sportmateApiBaseUrl=http://192.168.1.20:5000/
```

Debug builds permit cleartext HTTP for local development. Release builds disable cleartext HTTP and use a placeholder HTTPS endpoint that must be replaced before a real release.

## Physical phone over USB

1. On the phone, open Settings > About phone and tap Build number seven times to enable Developer Options (wording varies by manufacturer).
2. Open Developer Options and enable USB debugging.
3. Connect the phone to the development computer with a data-capable USB cable and approve the RSA debugging prompt on the phone.
4. From a terminal, verify the connection with `adb devices`; the phone should appear with status `device`.
5. Build the app with `.\gradlew.bat assembleDebug`.
6. Install it with `adb install .\app\build\outputs\apk\debug\app-debug.apk`.
7. Launch SportMate from the phone's app launcher. For subsequent installs use `adb install -r .\app\build\outputs\apk\debug\app-debug.apk`.

## Connect to the local backend

Start the backend on port 5000. For a USB connection, forward the port:

```powershell
adb reverse tcp:5000 tcp:5000
```

The debug default API URL is `http://localhost:5000/`, which reaches the computer through this reverse mapping. Remove the mapping with `adb reverse --remove tcp:5000` when finished.

For LAN instead, ensure the backend listens on `0.0.0.0:5000`, allow TCP 5000 through the computer firewall, and build with `-PsportmateApiBaseUrl=http://<computer-lan-ip>:5000/`. `API_BASE_URL` is defined once through the app's `BuildConfig`.