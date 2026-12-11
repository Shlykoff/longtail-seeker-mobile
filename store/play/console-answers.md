# Play Console answers (draft, check each against the live form before sending)

Written for the app as of v1.1 (11 Dec 2026). Where Google's wording is ambiguous the choice is marked REVIEW.

## Files
- App bundle: `app/app/build/outputs/bundle/release/app-release.aab` (build: `source ~/.tail-release/release.env && cd app && ./gradlew :app:bundleRelease`). Package `app.tail`, versionCode 2 (versionName 1.1), signed with the release key (use it as the upload key and let Play App Signing hold the app signing key).
- Icon `graphics/icon-512.png`, feature graphic `graphics/feature-graphic-1024x500.png`, text in `listing.md`, privacy policy in `privacy-policy.md` (public copy: `site/privacy.html`, deployed with the landing page).
- Phone screenshots: `screenshots/01..06-*.png` (1080x1920, real screens from a phone with captions; raw captures in `screenshots/raw/`).

## App setup
- App or game: App. Free. Default language English (United States).
- Category: Finance. (Tools is the fallback if Finance draws extra review.)
- Contact: email `shlykoff@gmail.com`, website `https://tail.shlykoff.com`; the repo is private, so the GitHub link is not usable as a website.
- Privacy policy URL: `https://tail.shlykoff.com/privacy`.

## App content
- Ads: No ads.
- App access: all functionality is available without special access. Reviewer note: "No account or login. On the first screen tap Explore without a wallet to use Scan, Alerts and RWA right away. To try Portfolio and Buy, install Solflare (or any Solana Mobile Wallet Adapter wallet), create a new wallet and tap Connect wallet in Tail. Scan any Solana mint address, for example DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263 (Bonk)."
- Target audience and content: 18+ only. Not designed for children. No Families program.
- Content rating (IARC questionnaire): category Utility/Productivity/Other is the closest; answer No to violence, sexual content, language, controlled substances, gambling, user-generated content, location sharing, and digital purchases inside the app. Expect Everyone / PEGI 3.
- News app: No. Government app: No. Health: No. COVID: No.
- Advertising ID: the app does not use it (declare "No").
- Permissions in the manifest: INTERNET, CAMERA (QR scan, on device), POST_NOTIFICATIONS (alerts).

## Financial features declaration
- Cryptocurrency exchanges and software wallets: No. Tail never holds keys or funds: the user's own wallet app signs every transaction. Google states non-custodial wallets are outside this policy, and Tail is not even a wallet. REVIEW: tick the option that matches the form's wording on the day.
- Tokenized digital assets: REVIEW. Tail shows prices of tokenized stocks, ETFs and commodities (RWA tab) and the buy action swaps SOL for a Solana token through Jupiter, signed in the user's wallet. Tail does not sell assets itself and has no way to earn them. If the form asks whether the app "enables users to buy", read the definition on the form before answering.
- Personal loans, banking, payments, insurance, investment advice: No. Tail says in the app and in the listing that it is not financial advice.

## Data safety
Data is collected if it leaves the device. Everything below is encrypted in transit (HTTPS). Users can ask for deletion (policy contact) and delete alerts in the app.

| Data type | Collected | Shared | Purpose | Notes |
|---|---|---|---|---|
| Device or other IDs | Yes | No | App functionality | Random install ID created by the app, and the FCM push token. |
| Financial info, other (public wallet address) | Yes | No (service providers: Coingecko, Jupiter) | App functionality | REVIEW: sent to look up balances and prepare a swap, not stored by the backend; may appear in request logs. A public address is not account info, but Google may read it as financial info. |
| App activity, other (token addresses and alert settings) | Yes | No | App functionality | Stored with the install ID until the alert is deleted or 7 days after it fires. |
| Location, contacts, photos, audio, health, messages, web history | No | | | The camera feeds an on-device QR reader only. |

- Data collection is not optional for the listed types (the app needs them to work), except notifications, which the user can deny.
- Data is encrypted in transit: Yes. Deletion request: Yes (policy contact, 30 days).
- Independent security review: No. Follows the Families policy: No.

## Release
- First upload to Internal testing to check the install and the signing, then promote to Production. The developer account is old, so the closed-test rule for new personal accounts does not apply.
- Release notes: `release-notes.md`.

## Open items
1. Landing page: https://tail.shlykoff.com (auto-deploys from `site/` on push to main; Vercel project tail-seeker).
2. Re-check the Financial features and Data safety answers against the live form.
3. Back up `~/.tail-release/` (the release keystore cannot be recovered).
