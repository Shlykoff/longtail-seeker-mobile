import { test } from "node:test";
import assert from "node:assert/strict";
import { evaluateAlert, describeAlert, fmtUsd } from "../src/alerts-eval.ts";

const snap = { priceUsd: 0.5, liquidityUsd: 20_000, top10Pct: 45 };

test("price alerts fire on the right side of the threshold", () => {
  assert.equal(evaluateAlert("price_above", 0.5, snap).fired, true);
  assert.equal(evaluateAlert("price_above", 0.6, snap).fired, false);
  assert.equal(evaluateAlert("price_below", 0.5, snap).fired, true);
  assert.equal(evaluateAlert("price_below", 0.4, snap).fired, false);
});

test("liquidity and holder alerts", () => {
  assert.equal(evaluateAlert("liquidity_below", 25_000, snap).fired, true);
  assert.equal(evaluateAlert("liquidity_below", 10_000, snap).fired, false);
  assert.equal(evaluateAlert("top10_above", 40, snap).fired, true);
  assert.equal(evaluateAlert("top10_above", 50, snap).fired, false);
});

test("unknown values never fire", () => {
  const empty = { priceUsd: null, liquidityUsd: null, top10Pct: null };
  for (const k of ["price_above", "price_below", "liquidity_below", "top10_above"] as const) {
    assert.deepEqual(evaluateAlert(k, 1, empty), { fired: false, value: null });
  }
});

test("usd formatting keeps tiny prices readable", () => {
  assert.equal(fmtUsd(1234.56), "$1,235");
  assert.equal(fmtUsd(12.3456), "$12.35");
  assert.equal(fmtUsd(0.000001234), "$0.00000123");
  assert.equal(fmtUsd(0), "$0");
});

test("push text", () => {
  const m = describeAlert("price_below", "BONK", 0.00002, 0.0000187);
  assert.equal(m.title, "BONK fell below $0.00002");
  assert.match(m.body, /\$0\.0000187/);
});
