# Tail backend API

Base: `https://<region>-longtail-seeker-mobile.cloudfunctions.net/api/v1` (Cloud Functions v2, function `api`).
All responses are JSON. Errors: `{ "error": { "code", "message" } }`. Every data response carries `attribution: "Data by Coingecko API"`.
Header `x-install-id: <uuid v4>` is generated once by the app; required for `/device` and `/alerts`. No accounts.
Limits (best effort, per instance): 60 req/min per install, 180 req/min per IP.

| Method, path | Screen | Notes |
|---|---|---|
| `GET /health` | | no upstream call |
| `GET /token/{address}` | 02-05 Scan, Verdict | token + market + holders + `verdict` |
| `GET /token/{address}/holders?limit=10` | 06 Top holders | `limit` 1-40. `source: "top_holders"` (Analyst+), else `source: "distribution"` fallback |
| `GET /prices?addresses=a,b,c` | 07 Buy estimate | 1-30 addresses: `priceUsd`, `change24hPct`, `reserveUsd` |
| `GET /portfolio/{wallet}` | 11 Portfolio | holdings, `risk` for the 8 biggest, `redFlagCount`, `pnl` (null if unavailable) |
| `GET /rwa?type=stock\|commodity\|etf` | 13 RWA list | |
| `GET /rwa/{id}?days=1\|7\|30\|90\|365` | 14 RWA detail | stats, `chart.points`, `onSolana[]` with `premiumPct` |
| `GET /swap/order?inputMint&outputMint&amount[&taker]` | 07 Buy | Jupiter Swap v2 `/order`. Amount in base units. Without `taker`: quote only. With `taker`: also `transaction` (base64) and `requestId` in `order` |
| `POST /swap/execute` `{signedTransaction, requestId}` | 07 Buy | Jupiter `/execute` after the wallet signed (MWA). Result is Jupiter's JSON in `result` |
| `PUT /device` `{fcmToken}` | 08 Alerts | register / refresh FCM token |
| `GET /alerts` | 08 Alerts | the install's alerts, newest first |
| `POST /alerts` `{token, kind, threshold}` | 09 Create alert | `kind`: `price_above`, `price_below`, `liquidity_below`, `top10_above`. Max 10 active per install |
| `DELETE /alerts/{id}` | 08 Alerts | |

## Verdict
`verdict: { score 0-100, level: "safe"|"caution"|"high_risk", headline, checks[], unknownCount }`; `established: boolean` sits next to it.
Each check: `{ id, label, status: "pass"|"warn"|"fail"|"unknown", penalty, detail }`. Rules are in `src/verdict.ts`.
Score = 100 minus penalties, then severity gates decide the level, and the score is capped to match it (High risk <= 39, Caution <= 69):
- High risk: honeypot, or two or more `fail` checks (for example a new token with thin liquidity, or mint plus freeze active).
- Never Safe: any `fail`, liquidity under $50K or unknown, unknown mint/freeze, or 3+ unknown checks.
- `established` (Coingecko-listed, GT-verified, $1M+ liquidity across pools): active mint/freeze is only a `warn`, and top-10 concentration is not penalised.

## Push
Alerts fire once. Data payload: `{ type: "alert", alertId, token, kind, value }`. Android channel id: `alerts`.
The message carries both `notification` (title, body) and `data`. In the background Android shows the notification itself; in the foreground the app builds it
(`push/Push.kt`). Either way the tap opens the app with the same extras (`type`, `token`) and the app lands on that token's verdict. The app also accepts a data-only message
with `title` and `body` in `data`, which is what the planned Swap shortcut (an extra Buy action on the notification) needs.
The scheduler (`checkAlerts`, every minute) checks price and liquidity each minute and holder share every 10 minutes.

## Config
`JUPITER_API_KEY` is optional (keyless quotes are limited to 0.5 req/s for the whole backend; get a free key at developers.jup.ag for real use).
`COINGECKO_API_KEY` in `functions/.env` (written by CI from the GitHub secret; see `.env.example`). Never commit it.
