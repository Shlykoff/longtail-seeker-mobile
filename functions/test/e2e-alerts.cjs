// End-to-end check of /device, /alerts and the alert scheduler against the Firestore emulator (live Coingecko for token info).
// FCM sending is NOT covered: the fake token is removed before the scheduler runs. Check pushes on a real phone.
// Run from functions/ (needs functions/.env with the Coingecko key, and Java 21+ for the emulator, e.g. the JDK inside Android Studio):
//   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" PATH="$JAVA_HOME/bin:$PATH" \
//     firebase emulators:start --only firestore --project demo-tail      (from the repo root)
//   npm run build && FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 GCLOUD_PROJECT=demo-tail node --env-file=.env test/e2e-alerts.cjs
const L = "../lib/";
const assert = require("node:assert/strict");
const { handleRequest } = require(L + "http.js");
const { runAlertCheck } = require(L + "scheduler.js");
const { db } = require(L + "db.js");
const { FieldValue } = require("firebase-admin/firestore");
const BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263";
const A = "11111111-1111-4111-8111-111111111111";
const B = "22222222-2222-4222-8222-222222222222";
const call = (method, url, install, body) => handleRequest({ method, url, headers: install ? { "x-install-id": install } : {}, body, ip: "127.0.0.1" });
const step = (n) => console.log("ok -", n);
(async () => {
  // clean slate
  await db().recursiveDelete(db().collection("alerts")); await db().recursiveDelete(db().collection("installs"));

  let r = await call("PUT", "/v1/device", A, { fcmToken: "x".repeat(40) }); assert.equal(r.status, 200); step("device registered");
  assert.equal((await db().doc(`installs/${A}`).get()).data().fcmToken.length, 40);
  r = await call("PUT", "/v1/device", A, { fcmToken: "short" }); assert.equal(r.status, 400); step("short fcm token rejected");
  r = await call("PUT", "/v1/device", null, { fcmToken: "x".repeat(40) }); assert.equal(r.status, 400); assert.equal(r.body.error.code, "install_id_required"); step("device needs install id");

  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "price_above", threshold: 1e-9 }); assert.equal(r.status, 201); const priceAlert = r.body.alert;
  assert.equal(priceAlert.symbol, "Bonk"); assert.equal(priceAlert.firedAt, null); step("price alert created (symbol resolved from Coingecko)");
  assert.equal(priceAlert.swap, false);
  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "liquidity_below", threshold: 1, swap: true }); assert.equal(r.status, 201); const liqAlert = r.body.alert; assert.equal(liqAlert.swap, true);
  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "top10_above", threshold: 1 }); assert.equal(r.status, 201); const holderAlert = r.body.alert; step("liquidity + holder alerts created");

  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "nope", threshold: 1 }); assert.equal(r.body.error.code, "bad_kind");
  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "price_above", threshold: -5 }); assert.equal(r.body.error.code, "bad_threshold");
  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "price_above", threshold: 1, swap: "yes" }); assert.equal(r.body.error.code, "bad_swap");
  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "top10_above", threshold: 150 }); assert.equal(r.body.error.code, "bad_threshold");
  r = await call("POST", "/v1/alerts", A, { token: "abc", kind: "price_above", threshold: 1 }); assert.equal(r.body.error.code, "bad_address");
  r = await call("POST", "/v1/alerts", A, { token: "1".repeat(44), kind: "price_above", threshold: 1 }); assert.equal(r.status, 404); step("validation errors, unknown token is 404 and stores nothing");

  r = await call("GET", "/v1/alerts", A); assert.equal(r.body.alerts.length, 3);
  r = await call("GET", "/v1/alerts", B); assert.equal(r.body.alerts.length, 0); step("alerts are isolated per install");
  r = await call("GET", "/v1/alerts", A); assert.deepEqual(r.body.alerts.filter((a) => a.swap).map((a) => a.id), [liqAlert.id]); step("swap flag is stored and listed");
  r = await call("GET", "/v1/alerts", A);
  assert.ok(r.body.alerts.every((a) => a.now === null || typeof a.now.priceUsd === "number"));
  assert.ok(r.body.alerts.some((a) => a.now && a.now.priceUsd > 0), "active alerts carry the live price"); step("GET /alerts includes the live price (one request for the tab)");
  r = await call("GET", "/v1/warmup", null); assert.equal(r.status, 200); step("warmup route needs no install id");

  // Paging contract (live Coingecko): walking the cursors yields every row exactly once, and bad input is a clean 400.
  const walk = async (path, key, limit) => {
    const seen = []; let cursor = null, total = null;
    do {
      const x = await call("GET", `${path}${path.includes("?") ? "&" : "?"}limit=${limit}${cursor ? "&cursor=" + encodeURIComponent(cursor) : ""}`, null);
      assert.equal(x.status, 200, JSON.stringify(x.body));
      seen.push(...x.body[key].map((row) => row.id ?? row.address)); total = x.body.total; cursor = x.body.nextCursor;
    } while (cursor);
    assert.equal(new Set(seen).size, seen.length, "no row twice"); assert.equal(seen.length, total, "walk length equals total");
    return seen.length;
  };
  assert.ok((await walk("/v1/rwa?type=etf", "items", 40)) > 100); step("RWA cursor walk covers the whole filtered list once");
  r = await call("GET", "/v1/rwa?q=tsla&limit=5", null); assert.ok(r.body.items.length > 0 && r.body.items[0].symbol.toLowerCase().startsWith("tsla")); step("RWA search ranks the ticker first");
  assert.equal((await call("GET", "/v1/rwa?cursor=garbage", null)).body.error.code, "bad_cursor");
  assert.equal((await call("GET", "/v1/rwa?limit=0", null)).body.error.code, "bad_limit");
  assert.equal((await walk("/v1/portfolio/GThUX1Atko4tqhN2NaiTazWSeFWMuiUvfFnyJyUghFMJ", "holdings", 10)) > 0, true); step("portfolio cursor walk, bad cursor/limit rejected");

  // Scheduler: clear the fake FCM token so the push step has nothing to send (no network to FCM from here).
  await db().doc(`installs/${A}`).update({ fcmToken: FieldValue.delete() });
  const t0 = Date.UTC(2026, 11, 10, 12, 10, 0); // minute 10: holder checks run
  let out = await runAlertCheck(t0); assert.deepEqual(out, { checked: 3, fired: 2 }, JSON.stringify(out)); step("scheduler fired price + holder alerts, left liquidity alert");
  r = await call("GET", "/v1/alerts", A);
  const byId = Object.fromEntries(r.body.alerts.map((a) => [a.id, a]));
  assert.ok(byId[priceAlert.id].firedAt && byId[priceAlert.id].firedValue > 0); assert.ok(byId[holderAlert.id].firedAt); assert.equal(byId[liqAlert.id].firedAt, null);
  out = await runAlertCheck(t0 + 60_000); assert.deepEqual(out, { checked: 1, fired: 0 }); step("no double firing; next minute only checks the active alert");
  out = await runAlertCheck(Date.UTC(2026, 11, 10, 12, 20, 0)); assert.equal(out.fired, 0); step("holder check at minute 20 does not refire");

  // holder alerts are skipped outside the 10-minute slot
  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "top10_above", threshold: 1 }); const h2 = r.body.alert;
  out = await runAlertCheck(Date.UTC(2026, 11, 10, 12, 21, 0)); assert.equal(out.fired, 0);
  assert.equal((await call("GET", "/v1/alerts", A)).body.alerts.find((a) => a.id === h2.id).firedAt, null); step("holder alerts wait for the 10-minute slot");

  // ownership + delete
  r = await call("DELETE", `/v1/alerts/${liqAlert.id}`, B); assert.equal(r.status, 404); step("cannot delete another install's alert");
  r = await call("DELETE", `/v1/alerts/${liqAlert.id}`, A); assert.equal(r.status, 200);
  r = await call("DELETE", `/v1/alerts/${liqAlert.id}`, A); assert.equal(r.status, 404);
  r = await call("DELETE", `/v1/alerts/zzz`, A); assert.equal(r.body.error.code, "bad_alert_id"); step("delete works once, bad ids rejected");

  // stale fired alerts are purged after 7 days
  await runAlertCheck(t0 + 8 * 24 * 3_600_000);
  r = await call("GET", "/v1/alerts", A); assert.ok(!r.body.alerts.some((a) => a.id === priceAlert.id || a.id === holderAlert.id)); step("fired alerts purged after 7 days");

  // per-install limit: 10 active
  await db().recursiveDelete(db().collection("alerts"));
  for (let i = 0; i < 10; i++) { r = await call("POST", "/v1/alerts", B, { token: BONK, kind: "price_below", threshold: 1e-9 + i * 1e-12 }); assert.equal(r.status, 201, JSON.stringify(r.body)); }
  r = await call("POST", "/v1/alerts", B, { token: BONK, kind: "price_below", threshold: 1 }); assert.equal(r.status, 409); assert.equal(r.body.error.code, "alert_limit");
  r = await call("POST", "/v1/alerts", A, { token: BONK, kind: "price_below", threshold: 1e-9 }); assert.equal(r.status, 201); step("limit of 10 active alerts per install, other installs unaffected");

  const doc = (await db().doc("alerts/index").get()).data(); console.log("index doc alerts:", Object.keys(doc.alerts).length, "bytes~", JSON.stringify(doc).length);
  console.log("ALL OK");
})().catch((e) => { console.error("FAILED:", e.message); process.exit(1); });
