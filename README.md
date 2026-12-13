# Tail

Pocket guard for long-tail Solana tokens. Know the token before you touch it.

Tail is a native Android app for Solana Seeker (it also runs on any Android 8+ phone with a Solana wallet app).
Every token gets a plain-language verdict (thin liquidity, mint authority not revoked, 3 holders own 80%)
shown at each step: scan, alert, swap, portfolio.

Built for the [Long Tail hackathon](https://superteam.fun/earn/hackathon/long-tail), Seeker Mobile track.

## Demo video (1 min)

[![Tail demo video](store/video/v3-thumbnail.png)](https://youtu.be/-pazl6YDoHg)

The video uses a public demo wallet, so no real funds are involved.

## Install

- **APK**: [`tail-v1.4.apk`](https://github.com/Shlykoff/longtail-seeker-mobile/releases/download/v1.4/tail-v1.4.apk) from the [latest release](https://github.com/Shlykoff/longtail-seeker-mobile/releases/latest) (Android 8+, signed by CI). SHA-256: `fa33c268e525800bdf1ca1cd1b4c2660e6734ff87bbb7ca859262d270be5d8a7`.
- **Landing page**: [tail.shlykoff.com](https://tail.shlykoff.com) (same APK, install steps, privacy policy).
- **Google Play**: package `app.tail`, version 1.4 is in review.

Open the app, connect any Solana wallet (Seeker Connect or Mobile Wallet Adapter) or tap "Explore without a wallet" to try Scan, Alerts and RWA right away.

<p>
  <img src="store/play/screenshots/01-verdict-top.png" width="24%" alt="Verdict">
  <img src="store/play/screenshots/03-verdict-checks.png" width="24%" alt="Risk checks">
  <img src="store/play/screenshots/04-scan-recents.png" width="24%" alt="Scan">
  <img src="store/play/screenshots/06-rwa-detail.png" width="24%" alt="RWA detail">
</p>

## What works

- **Connect**: Seeker Connect on a certified Seeker, otherwise Mobile Wallet Adapter with Solflare, Phantom or any other wallet. Connecting also runs a free Sign-In with Solana (no transaction, no funds move).
- **Scan**: QR code (CameraX + ML Kit, on device) or a pasted address. Verdict with 8 risk checks and a safety score, then the top holders and supply distribution.
- **Buy**: Jupiter swap quote and order through the backend; the transaction is signed in the wallet.
- **Alerts**: price, liquidity and top-10 holder thresholds, checked every minute by the backend. When one fires, the phone gets a push notification (Firebase Cloud Messaging); tapping it opens that token's verdict.
- **Portfolio**: value, 24h change and PnL for the connected wallet; positions load page by page while you scroll.
- **Home screen widget** (Jetpack Glance, from 2x1 up; 2x2 and 4x2 follow the Figma design): portfolio value, 24h change, a red-flag badge and a sparkline. Translucent, so the wallpaper shows. An empty wallet reads "Wallet is empty". It reloads on its own and opens the Portfolio tab.
- **RWA**: tokenized stocks, ETFs and commodities with price, chart and the Solana tokens that track them. Search by name or ticker, filter by type, endless scroll (about 1,100 assets).
- Loading: lists page in as you scroll (Paging 3, no "load more" button), skeleton rows instead of spinners, pull to refresh, old rows stay on screen while a refresh runs or fails, a Retry row when a page fails.
- Portrait only.
- Dark theme and a component library that mirror the Figma file one to one (Inter and JetBrains Mono).

Alerts can carry a one-tap "Buy 1 SOL" action (Swap shortcut, on by default).

Not done yet: light theme.

## How the CoinGecko API is used

The app never talks to CoinGecko directly: the key stays on the backend (Cloud Functions), never in the APK or in git.
Every screen that shows CoinGecko data says "Powered by Coingecko API" (tappable, links to coingecko.com), following the [attribution guide](https://brand.coingecko.com/resources/attribution-guide).

| Feature | CoinGecko Pro API endpoints |
|---|---|
| Verdict, token header | `/onchain/networks/solana/tokens/{address}/info` and `.../pools` (liquidity, pool age, trades, GT score) |
| Top holders, distribution | `/onchain/networks/solana/tokens/{address}/top_holders` |
| Portfolio, PnL | `/onchain/wallets/{wallet}/balances` and `/pnl` |
| Prices, buy estimate, alerts | `/onchain/simple/networks/solana/token_price/{addresses}` (batched) |
| RWA list, search and detail | `/rwas/markets` (paged; the search index is built from all its pages), `/rwas/{id}`, `/rwas/{id}/market_chart` |

Verdict rules are in [`functions/src/verdict.ts`](functions/src/verdict.ts). Unknown data is never counted as a pass.

## How Solana Mobile is used

- **Seeker Connect** (`com.solanamobile:seeker-connect`) for the Seeker's built-in wallet: sign-in and transaction signing.
- **Mobile Wallet Adapter** (`mobile-wallet-adapter-clientlib-ktx`) as the fallback for Solflare, Phantom and other wallet apps.
- Wallet order: certified Seeker, then any installed MWA wallet, otherwise a sheet that explains how to install one. The route is chosen before anything is shown, so there is no flash of the wrong wallet screen.
- The private key never leaves the wallet; every swap is signed there.
- The Seeker path follows the Seeker Connect docs but has not been tested on a real Seeker (none available). The MWA path is tested on a real phone with Solflare.

## Stack

Started from the official Solana Mobile `kotlin-compose-minimal` template (`npx solana-mobile@latest create`, first commit `5a9c503`, 9 Dec). Everything in the app and the backend was built after that, during the hackathon.

- `app/`: Kotlin, Jetpack Compose (Material 3), Paging 3, CameraX, ML Kit, Coil, Seeker Connect, MWA. minSdk 26, arm64 and armeabi-v7a.
- `functions/`: Firebase Cloud Functions v2 (TypeScript), Firestore for alerts and devices. API contract: [`functions/API.md`](functions/API.md).
- Swaps: Jupiter Swap v2, proxied by the backend.
- Push: Firebase Cloud Messaging. `app/app/google-services.json` is the Firebase client config (it holds no secret); without it the app does not build.

## Design system

[Figma file](https://www.figma.com/design/DNVsF170KbXsTf0qEbZBrQ) (Style Guide, Components, Screens, Data map; a copy to open in Figma is in [`design/tail.fig`](design/tail.fig)): a component library (Components page), and every screen is built from it. The Compose code follows the same split:
screens in `ui/<feature>/` only compose components from `ui/components/`, which mirror the Figma component sets by name and variant.

| File | Components (Figma name) |
|---|---|
| `Buttons.kt` | `TailButton` (Button: Primary, Tonal, Outline, Text, Danger, sizes L and M), `TailIconButton` (IconButton) |
| `Indicators.kt` | `VerdictBadge`, `TailChip` / `TagChip` (Chip), `PriceChange`, `TokenAvatar`, `Sparkline`, `ScoreGauge`, `TailSwitch` |
| `Fields.kt` | `TailTextField` (TextField: default, focused, filled, error) |
| `Rows.kt` | `TokenRow`, `CheckRow`, `HolderRow`, `AlertRow`, `StatTile` |
| `Bars.kt` | `TopAppBar` (title and back), `BottomNav` with `NavItem`, `WalletChip` |
| `Layout.kt` | `TailDivider`, `Attribution`, `SectionTitle`, `TailCard` / `CardList`, `Banner`, `TailSheet`, `Skeleton`, `AddressChip`, `CardListRow`, `TailRefreshBox` |
| `Paged.kt` | `skeletonCard`, `pagedCard` (rows of a paged list as one card with footer skeletons), `RetryRow` |
| `TailIcons.kt` | the 29 Figma icons (24 px grid, 2 px round strokes) |

Colors, type and radii come from the Figma variables (`ui/theme/`). New UI starts as a Figma component, then gets a composable with the same name.

## Build and run

Needs Android Studio (its bundled JDK works) and an Android phone with USB debugging.

```bash
cd app
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # or any JDK 17+
./gradlew :app:assembleDebug          # uses the deployed backend
./gradlew :app:testDebugUnitTest      # unit tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Point the app at another backend, for example a local one through `adb reverse tcp:8787 tcp:8787`:

```bash
./gradlew :app:assembleDebug -PtailApiBase=http://localhost:8787/v1
```

The connect screen has an "Explore without a wallet" link: Scan, Alerts and RWA work without one, and Portfolio offers a Connect button.

Backend:

```bash
cd functions
cp .env.example .env                  # add COINGECKO_API_KEY (and optionally JUPITER_API_KEY)
npm ci && npm run typecheck && npm test
npm run build && node --env-file=.env scripts/local-api.cjs   # the API on http://localhost:8787 for phone testing
```

## Deploy

Pushes to `main` that touch `functions/**`, the Firebase config or the workflow run
[`backend.yml`](.github/workflows/backend.yml): typecheck, tests, then `firebase deploy` of functions and Firestore.
It needs the repository secrets `COINGECKO_API_KEY`, `GCP_SA_KEY` (optional `JUPITER_API_KEY`) and the variable `FIREBASE_PROJECT_ID`.
The Firebase project must be on the Blaze plan with the Cloud Billing API enabled.

## Release APK

Pushing a tag such as `v1.0` runs [`release.yml`](.github/workflows/release.yml): unit tests, a signed release build and a GitHub release with `tail-v1.0.apk`.
The signing key is never in the repo. It lives in four repository secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
A local signed build: `source ~/.tail-release/release.env && cd app && ./gradlew :app:assembleRelease`. Without `TAIL_KEYSTORE` the release build is unsigned.

## Layout

```
app/        Android app (package app.tail): data/ (API client, models), ui/ (feature screens, theme/, components/ = Figma library), wallet/, push/ (FCM), widget/ (Glance)
functions/  backend, tests, scripts/ (local API for phone testing), API.md
```

---

Powered by [CoinGecko API](https://www.coingecko.com/en/api).
