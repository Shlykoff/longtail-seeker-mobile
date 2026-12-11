# Tail backend API

Base: `https://<region>-longtail-seeker-mobile.cloudfunctions.net/api/v1` (Cloud Functions v2, function `api`).
All responses are JSON. Errors: `{ "error": { "code", "message" } }`. Every data response carries `attribution: "Data by Coingecko API"`.
Header `x-install-id: <uuid v4>` is generated once by the app; required for `/device` and `/alerts`. No accounts.
Limits (best effort, per instance): 60 req/min per install, 180 req/min per IP.

| Method, path | Screen | Notes |
|---|---|---|
| `GET /health` | | no upstream call |
| `GET /warmup` | | called by the scheduler every minute: keeps an instance and its Firestore connection alive (see Speed) |
| `GET /token/{address}` | 02-05 Scan, Verdict | token + market + holders + `verdict` |
| `GET /token/{address}/holders?limit=10` | 06 Top holders | `limit` 1-40. `source: "top_holders"` (Analyst+), else `source: "distribution"` fallback |
| `GET /prices?addresses=a,b,c` | 07 Buy estimate | 1-30 addresses: `priceUsd`, `change24hPct`, `reserveUsd` |
| `GET /portfolio/{wallet}?limit=&cursor=` | 11 Portfolio | paged, see Paging. One page of holdings (each with `change24hPct`), `risk` for the first 8 non-native rows of the page (verdicts slower than 5 s stay `null`), `redFlagCount` (this page), `pnl` and `totalValueUsd` for the whole wallet (`pnl` null if unavailable) |
| `GET /rwa?type=stock\|commodity\|etf&q=&limit=&cursor=` | 13 RWA list | paged, see Paging. `q`: name or ticker search, best match first |
| `GET /rwa/{id}?days=1\|7\|30\|90\|365` | 14 RWA detail | stats, `chart.points`, `onSolana[]` with `premiumPct` |
| `GET /swap/order?inputMint&outputMint&amount[&taker]` | 07 Buy | Jupiter Swap v2 `/order`. Amount in base units. Without `taker`: quote only. With `taker`: also `transaction` (base64) and `requestId` in `order` |
| `POST /swap/execute` `{signedTransaction, requestId}` | 07 Buy | Jupiter `/execute` after the wallet signed (MWA). Result is Jupiter's JSON in `result` |
| `PUT /device` `{fcmToken}` | 08 Alerts | register / refresh FCM token |
| `GET /alerts` | 08 Alerts | the install's alerts, newest first. Active ones carry `now: { priceUsd, liquidityUsd }` (null if unavailable), so the tab needs one request |
| `POST /alerts` `{token, kind, threshold, swap?}` | 09 Create alert | `kind`: `price_above`, `price_below`, `liquidity_below`, `top10_above`. `swap` (boolean, default false): the push gets a "Buy 1 SOL" action. Max 10 active per install |
| `DELETE /alerts/{id}` | 08 Alerts | |

## Paging
`/rwa` and `/portfolio/{wallet}` are cursor-paged; the app loads the next page by itself while the user scrolls (no button).
Response fields: `items` (`/rwa`) or `holdings` (`/portfolio`), `total`, `nextCursor`.
- `limit`: rows per page. `/rwa` 1-100 (default 100), `/portfolio` 1-50 (default 50). Without `limit` and `cursor` you get the first page of that size, as before the paging existed. Not a whole number in range: `400 bad_limit`.
- `nextCursor`: opaque string. Send it back unchanged as `cursor` for the next page; `null` means this was the last page. Do not parse it, do not keep it across a filter change or a refresh.
- A cursor only works for the list it came from (same `type`, `q` or wallet). Anything else: `400 bad_cursor`, start again without a cursor.
- `total`: rows behind the filter, across all pages (the app shows it as a count). `/rwa`: exact (Coingecko's `total` header, or the match count of a search). `/portfolio`: wallet positions above $0.01 (`total_holdings`). `null` if unknown: then a page shorter than `limit` is the last.
- Order is fixed for a given filter: `/rwa` browse by market cap; `/rwa?q=` exact ticker, ticker prefix, name or word of the name starting with it, then anything containing it (ties by market cap); `/portfolio` by USD value, biggest first.
  Prices move between pages, so a row near a page edge can swap pages: the app drops a repeated `id` / `address`. A pull to refresh starts again from the first page.
- Upstream is read in fixed pages of 100 (the whole list in pages of 250 for search), so scrolling mostly hits the 60 s cache, and a page after the first is usually answered in under half a second.
- `/portfolio`: `totalValueUsd`, `pnl` and `total` describe the whole wallet and come with every page (they can differ by live price drift); `redFlagCount` counts only the checked rows of that page.
  PnL per token comes from the wallet's first 300 PnL rows; a position beyond them has `pnl: null`.
- `/rwa` lists assets that have a tokenized market (~1100 of the ~1900 RWAs Coingecko knows).

## Speed and failures
- Upstream (Coingecko) calls have a 6 s cap per attempt. If the first attempt has not answered in 2.5 s a second one races it, so one hung connection no longer costs 20 s
  (production saw `/holders`, `/prices` and `/rwa` at 20 s and `/token` hitting the 30 s limit before this).
- Stale-if-error: when the upstream fails, an answer that expired less than 10 minutes ago is served instead of an error. The alert checker never accepts stale prices.
- `/token/{address}/holders` waits at most 4 s for the beta `top_holders` endpoint, then answers with the `distribution` fallback.
- JSON over 1 KB is gzip-compressed when the client sends `Accept-Encoding: gzip` (`/rwa`: 134 KB to 8 KB). The RWA list no longer carries `sparkline7d` (the app never drew it).
- `checkAlerts` pings `/warmup` once a minute, so the `api` instance is usually already warm (cold start was ~3 s). Costs nothing extra and adds no Scheduler job.
- Slow upstream calls (over 2.5 s or retried), failed ones, served-stale answers and requests over 3 s are logged as WARNING with the path and timings (Cloud Logging, service `api`).

## Verdict
`verdict: { score 0-100, level: "safe"|"caution"|"high_risk", headline, checks[], unknownCount }`; `established: boolean` sits next to it.
Each check: `{ id, label, status: "pass"|"warn"|"fail"|"unknown", penalty, detail }`. Rules are in `src/verdict.ts`.
Score = 100 minus penalties, then severity gates decide the level, and the score is capped to match it (High risk <= 39, Caution <= 69):
- High risk: honeypot, or two or more `fail` checks (for example a new token with thin liquidity, or mint plus freeze active).
- Never Safe: any `fail`, liquidity under $50K or unknown, unknown mint/freeze, or 3+ unknown checks.
- `established` (Coingecko-listed, GT-verified, $1M+ liquidity across pools): active mint/freeze is only a `warn`, and top-10 concentration is not penalised.

## Push
Alerts fire once. Data payload: `{ type: "alert", alertId, token, symbol, kind, value }`, plus `swap: "1"` for alerts created with the Swap shortcut. Android channel id: `alerts`.
A plain alert carries both `notification` (title, body) and `data`. In the background Android shows the notification itself; in the foreground the app builds it
(`push/Push.kt`). Either way the tap opens the app with the same extras (`type`, `token`) and the app lands on that token's verdict.
A swap alert is data-only (`title` and `body` ride inside `data`, `push-message.ts`): Android would draw a `notification` block itself and the app could not add the action,
so the app always builds the notification and adds **Buy 1 SOL**, which opens the verdict with the buy sheet set to 1 SOL (the wallet still signs).
The scheduler (`checkAlerts`, every minute) checks price and liquidity each minute and holder share every 10 minutes.

## Config
`JUPITER_API_KEY` is optional (keyless quotes are limited to 0.5 req/s for the whole backend; get a free key at developers.jup.ag for real use).
`COINGECKO_API_KEY` in `functions/.env` (written by CI from the GitHub secret; see `.env.example`). Never commit it.
