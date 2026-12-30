# Tail privacy policy

Effective December 11, 2026. Tail is an Android app that shows risk verdicts for Solana tokens. This page says what it collects, why, and who else sees it.

Contact: contact@shlykoff.com

## What Tail does not collect
- No account, name, email, phone number or password.
- No private keys or seed phrases. Your wallet app holds your keys and signs every transaction itself.
- No advertising ID, no analytics SDK, no ads, no tracking across apps.
- No photos or video. The camera is used only on your phone to read a QR code, and the picture never leaves the device.

## What Tail sends to its server
Tail talks to its own backend (Google Cloud Functions in the United States) over HTTPS. The backend receives:
- **A random install ID.** The app creates it on first start. It is not derived from you, your wallet or your phone. It is sent with every request and groups the alerts you create.
- **A push token** from Firebase Cloud Messaging, so alerts can reach your phone.
- **Token addresses** you scan, search or set alerts for, and the alert settings (kind, threshold, whether the swap shortcut is on).
- **Your wallet's public address** when you open the portfolio, the home screen widget or the buy screen. It is used to look up balances and prepare a swap. The backend does not store it.
- **Swap details** (the token, the amount and your public address) when you ask for a swap quote. The backend relays them to Jupiter. The transaction is signed in your wallet, not in Tail.

## What the server keeps
- Per install: the push token and the time it was last updated.
- Per alert: the install ID, the token address, symbol and name, the threshold, the swap shortcut flag, and when it was created and fired. An alert that has fired is deleted after 7 days. Deleting an alert in the app removes it right away.
- Short-lived caches of public market data.
- Standard server logs (request path, status, timing) kept by Google Cloud for diagnostics. A request path can contain a token or wallet address.

Everything on the server is sent over an encrypted connection and stored in Google Firestore, which encrypts data at rest.

## What stays on your phone
Your install ID, the last scanned tokens, the connected wallet address and the wallet's session token (issued by your wallet app), and widget data. Clearing the app's storage or uninstalling removes all of it.

## Who else receives data
- **Coingecko** supplies all market, token, holder and portfolio data. The backend sends it token and wallet addresses to answer your requests, and never your install ID. Their policy: https://www.coingecko.com/en/privacy
- **Jupiter** builds and submits swaps you confirm in your wallet. Their policy: https://jup.ag/privacy-policy
- **Google (Firebase Cloud Messaging and Cloud Functions)** delivers push notifications and hosts the backend. Their policy: https://policies.google.com/privacy
- **Token images** are loaded straight from the image hosts that Coingecko lists, so those hosts see your IP address.
- **Your wallet app** (for example Solflare or Phantom) handles signing under its own privacy policy.

Tail does not sell data and does not share it for advertising.

## Your choices
- Turn off the swap shortcut or delete an alert in the app at any time.
- Deny the notification permission: Tail still works, alerts will not reach you.
- To delete everything the server holds for your install (push token and alerts), write to the contact address with your install ID, or uninstall the app and write to us. We delete it within 30 days.

## Children
Tail is meant for adults. It is not directed to children under 18.

## Not financial advice
Verdicts are automated estimates from public data. They do not guarantee that a token is safe, and nothing in Tail is investment advice.

## Changes
If this policy changes, the new version is published at this address with a new effective date.
