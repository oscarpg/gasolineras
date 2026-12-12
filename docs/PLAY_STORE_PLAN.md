# Gasolineras on Google Play, with a Premium tier — plan

Status: proposal (2026-12-12). Extends `docs/ANDROID_PLAN.md` (Phase 9, "Play Store publishing").

## 1. Goal and scope

Publish the Android app on Google Play as a free app with a one-off in-app purchase, **Premium**,
that unlocks:

1. **Google as map provider** instead of OpenStreetMap (OpenFreeMap tiles + Nominatim + OSRM).
2. **More than one car.** Free users keep exactly one car.

Everything else stays free. The web app is out of scope and stays free (see §8, open questions).

## 2. What the codebase already gives us

| Need                    | Already there                                                                                                              | Gap                                                                          |
| ----------------------- | -------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------- |
| Swappable map           | `map-api` (`MapRenderer`, `MapContent`, `MapStyle`) with `map-maplibre` behind it; `MapModule` is the single binding point | A `map-google` module; runtime (not compile-time) choice of renderer         |
| Swappable services      | `Geocoder` and `Router` interfaces in `data/geo`, wired in `AppContainer`                                                  | Google implementations; runtime choice                                       |
| Several cars            | `Preferences.cars` + `activeCarId`, `saveCar` / `updateCar` / `deleteCar` transitions, settings UI list                    | A limit for free users, an upsell, a downgrade policy                        |
| Signed release pipeline | `android-release.yml` builds a signed, minified APK from a tag; keystore in repository secrets                             | AAB output, Play upload, Play App Signing                                    |
| Store-ready basics      | targetSdk 36, minSdk 26, no background location, ES/EN strings, changelog/release notes                                    | Privacy policy, data-safety form, listing assets, government-data disclaimer |

## 3. Key decisions (recommended)

| #   | Decision                                                                                                                                                                                                                                                                                                                                                                                        |
| --- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| D1  | **Launch free first, add Premium in the next release.** Personal developer accounts must run a closed test (12 testers, 14 consecutive days) before production; start that clock with the current app while Premium is built.                                                                                                                                                                   |
| D2  | **One-time purchase** (non-consumable in-app product `premium`), not a subscription, as long as Premium has no per-request cost to us (see D4). Suggested price: 2,99 €.                                                                                                                                                                                                                        |
| D3  | **Play App Signing with the existing release key** (upload it with PEPK instead of letting Google generate one), so users who installed the GitHub APK can update from Play without uninstalling and keep their settings. Use a new upload key for CI.                                                                                                                                          |
| D4  | **Premium "Google" = Google map (Maps SDK for Android) + Google place search.** Maps SDK dynamic maps on Android have no per-load charge, so it fits a one-off price. Keep OSRM for routes and detour checks at first: Routes API route matrices are billed per element and a route check sends many (30 stations × 3 points per batch), which only a subscription or tight quotas could cover. |
| D5  | **Google content only on a Google map.** Maps Platform terms forbid showing Google Places/geocoding/route results on a non-Google map, so Google services are switched on together with the Google renderer, never alone.                                                                                                                                                                       |
| D6  | **Free users: one car. Existing users are grandfathered**: whoever already has several cars when upgrading to the first Premium version keeps using them (cannot add more without Premium). Data is never deleted on downgrade or refund.                                                                                                                                                       |
| D7  | **Play becomes the only release channel** for the app id `es.gasolineras`. GitHub Releases stop publishing release APKs (Play Billing does not work outside Play installs); the debug pre-release (`es.gasolineras.debug`) stays.                                                                                                                                                               |
| D8  | Entitlement checked **on device** with `queryPurchasesAsync` and cached locally for offline use; no backend while Premium only unlocks local features and free-to-us Google maps. A backend appears only if paid Google APIs are added (§6, Phase 6).                                                                                                                                           |

## 4. Architecture changes

### 4.1 Billing / entitlement

- New module `:billing` (Android library):
  - `BillingGateway` interface (connect, query product details, launch purchase flow, query purchases,
    acknowledge) + `PlayBillingGateway` on the current Play Billing Library; a `FakeBillingGateway`
    for unit and UI tests.
  - `EntitlementRepository` exposing `StateFlow<Entitlement>` (`Free`, `Premium`, `Pending`). It
    refreshes on app start and on resume, acknowledges new purchases (Play refunds unacknowledged
    ones after 3 days), handles pending payments, and caches the last known state in `filesDir` so
    Premium works offline.
- `AppContainer` builds it; `MainViewModel` merges it into the UI state.
- Settings gets a **Premium** section: price from `ProductDetails`, buy button, "Restore purchases",
  and a short list of what it unlocks.

### 4.2 Several cars behind Premium

- Keep the rule pure and testable in `:state`: `AppState.canAddCar(isPremium, grandfathered)` and
  a guard in `saveCar` (adding a new car only; editing or deleting is always allowed).
- `Preferences` gains `multiCarGrandfathered: Boolean`, set once by a codec migration when the stored
  preferences already hold more than one car.
- On downgrade (refund, or a test purchase revoked): cars stay stored, only the active one is used
  for cost calculations, and the others are shown locked with the upsell. The widget keeps using the
  active car.
- Settings: "Add car" opens the upsell instead of the dialog when the limit is reached.

### 4.3 Google map renderer

- New module `:map-google` implementing `MapRenderer` with Maps Compose (+ its utils for
  clustering):
  - Bubble markers: render the existing badge/price bubble to bitmaps and cache `BitmapDescriptor`s
    by `(badge, label, color, selected)`; clustering for low zooms to keep frame times similar to the
    MapLibre symbol layer (reuse `FrameMeter` in diagnostics to compare).
  - Route polyline, user position, camera animation and `onCameraIdle` mapped one-to-one.
  - Dark theme with a map style (JSON or cloud Map ID).
- `MapModule` becomes runtime: `rendererFor(provider: MapProvider)`; the main screen swaps renderers
  when the effective provider changes. MapLibre stays the default and the fallback (e.g. no Google
  Play services on the device).
- New preference `mapProvider` (`OSM` | `GOOGLE`); effective provider = `GOOGLE` only if Premium,
  otherwise `OSM`.
- API key: `MAPS_API_KEY` injected at build time (Secrets Gradle plugin or a CI secret into
  `manifestPlaceholders`), restricted in Google Cloud to `es.gasolineras` + the Play signing and
  upload SHA-1s, Maps SDK for Android only.
- Size: both map SDKs ship in one AAB; measure download size and keep R8 rules tight.

### 4.4 Google services (optional, Phase 6)

- `GooglePlacesGeocoder : Geocoder` (Places autocomplete in the search bar) and, if ever worth it,
  `GoogleRouter : Router` (Routes API).
- Web-service keys inside an APK can be extracted, so these go through a small proxy (e.g. Cloud Run)
  that checks a Play Integrity token and the Premium purchase token before forwarding; per-user rate
  limits and daily quotas in Google Cloud; budget alerts.
- Respect Google caching rules (no long-term storage of Google results beyond what the terms allow).
- Only active when the Google renderer is (D5).

### 4.5 Build and release

- `bundleRelease` (AAB) in `android-release.yml`, signed with the upload key; upload to the Play
  internal track with a Play Developer API service account (Gradle Play Publisher or an upload
  action), then promote manually in Play Console.
- `versionCode` keeps coming from the run number (must only grow; Play rejects reused codes).
- Release notes: the `CHANGELOG.md` entry, cut to Play's 500-character limit per language.

## 5. Play Console checklist

- Developer account (personal or organisation; organisation avoids the 12-tester rule but needs a
  D-U-N-S number), identity verification, **payments profile** (merchant account, tax and bank
  details) — required before selling.
- App: name, default language Spanish, English translation, category Maps & Navigation, free.
- **Privacy policy** page (host on GitHub Pages next to the web app): location used only on device
  and sent to the routing/geocoding services to answer the request; no account; no analytics; what
  Google receives when the Google map is on; purchases handled by Google Play.
- **Data safety**: precise and approximate location (collected, not stored by us, shared with
  OSRM/Nominatim/Google for app functionality); purchase history if a backend verifies tokens;
  encrypted in transit; no data deletion request needed (no account).
- **Government information**: the listing and the About screen must say the prices come from MITECO
  open data and that the app is not affiliated with or endorsed by the Spanish government, with a
  link to the source (Play's misleading-claims policy).
- **Brand logos**: trademarks shown only to identify stations; keep the note in About and the
  listing. If a policy review flags them, fall back to the initials badge (already supported by
  `MarkerBadge`).
- Content rating questionnaire, target audience (18+ or "not for children"), ads: none, news: no.
- Listing assets: 512×512 icon, 1024×500 feature graphic, phone screenshots ES/EN (map, list, route,
  widget, Premium), short and full description.
- In-app product `premium` with ES/EN title and description; license testers for test purchases.

## 6. Phases

| Phase | Content                                                                                                                                                      | Estimate   |
| ----- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------- |
| 0     | Accounts and decisions: developer account, payments profile, Google Cloud project with billing, budget alerts and quotas; confirm D1–D8                      | 2–3 days\* |
| 1     | Play readiness of the current app: AAB + Play App Signing with existing key, CI upload to internal track, privacy policy, disclaimers, data safety, listing  | 3–4 days   |
| 2     | Closed test with ≥12 testers for 14 days (runs in parallel with 3–5), then production release of the free app                                                | 14+ days   |
| 3     | `:billing` module, entitlement, Premium section in settings, restore, tests with the fake gateway and license testers                                        | 4–5 days   |
| 4     | Car limit, grandfathering migration, upsell, downgrade behaviour; state and codec tests                                                                      | 2 days     |
| 5     | `:map-google` renderer, provider preference, runtime switch, key restriction, marker/cluster performance check against MapLibre, UI tests for both renderers | 6–8 days   |
| 6     | _Optional:_ proxy + Places search (and Routes API only with a subscription or strict quotas)                                                                 | 5–7 days   |
| 7     | Premium launch: create the product, staged rollout (20 % → 100 %), changelog, monitor Play vitals, refunds and Maps usage                                    | 1–2 days   |

\* Google's identity and payments-profile checks can take several days.

**Rough total to Premium on Play without Phase 6:** about 4 weeks of work, 5–6 calendar weeks
including the closed test and reviews.

## 7. Testing

- Unit: entitlement state machine (purchase, pending, acknowledge, refund/revoke, offline cache),
  car-limit and grandfathering transitions, preferences migration.
- UI (`ScreensTest`): upsell when adding a second car as Free; Premium unlocks it; provider switch
  only offered with Premium; app works with each renderer.
- Play: license testers with test cards (approved, declined, slow/pending), Play Billing Lab for
  country/price checks, internal track before every promotion.
- Diagnostics screen: add entitlement state and active map provider to the report.

## 8. Open questions

1. **Web parity:** the web app offers several cars for free. Keep it (Premium is an Android
   convenience), or limit it too? Recommendation: keep the web free; it has no Google map.
2. **Google routing:** worth a subscription later (traffic-aware detours), or stay on OSRM? OSRM's
   public demo server is not meant for app traffic either; a self-hosted OSRM may be needed if
   installs grow, independent of Premium.
3. **Grandfathering scope:** only multi-car (recommended), or a free Premium for every user who
   installed the GitHub APK?
4. **Account type:** personal (12-tester closed test) or organisation (D-U-N-S, no tester rule).

## 9. Risks

| Risk                                          | Mitigation                                                           |
| --------------------------------------------- | -------------------------------------------------------------------- |
| Rejection over government data or brand logos | Disclaimers from day one; initials fallback for logos                |
| Google Maps costs if paid APIs are added      | D4/D5; quotas, budget alerts, proxy with Integrity + purchase checks |
| Existing APK users cannot update from Play    | D3 (same signing key); announce the move in the last GitHub release  |
| Users angry about losing multi-car            | D6 grandfathering; data never deleted                                |
| Google renderer slower with many markers      | Bitmap cache + clustering; compare with `FrameMeter` before release  |
| Devices without Google Play services          | Fall back to MapLibre; Premium purchase not possible there anyway    |
