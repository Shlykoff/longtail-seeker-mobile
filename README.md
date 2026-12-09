# Tail

Pocket guard for long-tail Solana tokens. Know the token before you touch it.

Tail is a native Android app for Solana Seeker. Every token gets a plain-language verdict
(thin liquidity, mint authority not revoked, 3 holders own 80%) shown at each step:
scan, alert, swap, portfolio.

Built for the [Long Tail hackathon](https://superteam.fun/earn/hackathon/long-tail), Seeker Mobile track.

## Planned features

- **Scan**: QR code or token address, get a verdict, buy through your wallet
- **Alerts**: push notifications on price, liquidity or holder concentration thresholds
- **Portfolio**: value, PnL and red flags on risky tokens, plus a home screen widget
- **RWA**: tokenized stocks with price, chart and Solana tokens

## Stack

- Android app: Kotlin, Jetpack Compose, Mobile Wallet Adapter (`app/`)
- Backend: Firebase Cloud Functions (TypeScript), proxy to the CoinGecko API (`functions/`, API contract in [`functions/API.md`](functions/API.md))

## Status

Work in progress. The backend is written and tested; the app is next.

---

Data by [CoinGecko API](https://www.coingecko.com/en/api).
