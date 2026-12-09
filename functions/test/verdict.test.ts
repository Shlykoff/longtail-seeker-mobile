import { test } from "node:test";
import assert from "node:assert/strict";
import { computeVerdict, type CheckId, type VerdictInput } from "../src/verdict.ts";

const NOW = Date.parse("2026-12-10T00:00:00Z");
const clean: VerdictInput = {
  mintAuthority: "no",
  freezeAuthority: "no",
  isHoneypot: false,
  liquidityUsd: 500_000,
  poolCreatedAt: "2026-01-01T00:00:00Z",
  top10Pct: 12,
  devHoldingPct: 1,
  buys: 60,
  sells: 40,
  nowMs: NOW,
};
const penalty = (input: VerdictInput, id: CheckId) => computeVerdict(input).checks.find((c) => c.id === id)?.penalty;

test("clean token scores 100 and is safe", () => {
  const v = computeVerdict(clean);
  assert.equal(v.score, 100);
  assert.equal(v.level, "safe");
  assert.equal(v.unknownCount, 0);
  assert.equal(v.headline, "No red flags found.");
});

// --- penalties per rule (read from the check, so severity gates don't hide them) ---
test("liquidity tier boundaries", () => {
  assert.equal(penalty({ ...clean, liquidityUsd: 9_999 }, "liquidity"), 25);
  assert.equal(penalty({ ...clean, liquidityUsd: 10_000 }, "liquidity"), 12);
  assert.equal(penalty({ ...clean, liquidityUsd: 49_999 }, "liquidity"), 12);
  assert.equal(penalty({ ...clean, liquidityUsd: 50_000 }, "liquidity"), 0);
});

test("pool age tiers", () => {
  assert.equal(penalty({ ...clean, poolCreatedAt: "2026-12-09T20:00:00Z" }, "pool_age"), 15);
  assert.equal(penalty({ ...clean, poolCreatedAt: "2026-12-05T00:00:00Z" }, "pool_age"), 8);
  assert.equal(penalty({ ...clean, poolCreatedAt: "2026-11-01T00:00:00Z" }, "pool_age"), 0);
});

test("holder concentration and developer share", () => {
  assert.equal(penalty({ ...clean, top10Pct: 61 }, "top10_holders"), 25);
  assert.equal(penalty({ ...clean, top10Pct: 31 }, "top10_holders"), 8);
  assert.equal(penalty({ ...clean, devHoldingPct: 21 }, "developer_holding"), 15);
  assert.equal(penalty({ ...clean, devHoldingPct: 11 }, "developer_holding"), 6);
});

test("sell pressure needs a sample of 10 trades", () => {
  assert.equal(computeVerdict({ ...clean, buys: 1, sells: 5 }).checks.find((c) => c.id === "sell_pressure")?.status, "unknown");
  assert.equal(penalty({ ...clean, buys: 30, sells: 70 }, "sell_pressure"), 10);
  assert.equal(computeVerdict({ ...clean, buys: 30, sells: 70 }).score, 90);
});

// --- levels ---
test("active mint authority alone is never Safe (the sum would have said 70 = Safe)", () => {
  const v = computeVerdict({ ...clean, mintAuthority: "yes" });
  assert.equal(v.level, "caution");
  assert.ok(v.score <= 69);
});

test("a token that is new AND thin is High risk", () => {
  const v = computeVerdict({ ...clean, poolCreatedAt: "2026-12-09T20:00:00Z", liquidityUsd: 1_500 });
  assert.equal(v.level, "high_risk");
  assert.ok(v.score <= 39);
});

test("liquidity under $50K is never Safe (LIANG, FUNNY in live data)", () => {
  const v = computeVerdict({ ...clean, liquidityUsd: 40_000 });
  assert.equal(v.level, "caution");
  assert.equal(computeVerdict({ ...clean, liquidityUsd: 50_000 }).level, "safe");
  assert.equal(computeVerdict({ ...clean, liquidityUsd: null }).level, "caution");
});

test("new with ok liquidity is Caution, not Safe", () => {
  const v = computeVerdict({ ...clean, poolCreatedAt: "2026-12-09T20:00:00Z", liquidityUsd: 30_000 });
  assert.equal(v.level, "caution");
});

test("near-total concentration plus no liquidity is High risk", () => {
  const v = computeVerdict({ ...clean, top10Pct: 99.99, liquidityUsd: 13 });
  assert.equal(v.level, "high_risk");
});

test("active mint + freeze is High risk for a regular token", () => {
  const v = computeVerdict({ ...clean, mintAuthority: "yes", freezeAuthority: "yes", liquidityUsd: 5_000 });
  assert.equal(v.level, "high_risk");
  assert.match(v.headline, /^High risk: /);
});

test("honeypot is High risk on its own", () => {
  const v = computeVerdict({ ...clean, isHoneypot: true });
  assert.equal(v.level, "high_risk");
  assert.ok(v.score <= 39);
});

test("score always matches the label", () => {
  for (const input of [clean, { ...clean, mintAuthority: "yes" }, { ...clean, isHoneypot: true }, { ...clean, mintAuthority: null }]) {
    const v = computeVerdict(input);
    if (v.level === "high_risk") assert.ok(v.score <= 39);
    if (v.level === "caution") assert.ok(v.score >= 0 && v.score <= 69);
  }
});

// --- unknown data ---
test("unknown authorities never read as safe", () => {
  const v = computeVerdict({ ...clean, mintAuthority: null, freezeAuthority: undefined, isHoneypot: "unknown" });
  assert.equal(v.level, "caution");
  assert.equal(v.unknownCount, 3);
});

test("honeypot unknown alone does not cap (live Solana data: BONK, USDC, wSOL all say unknown)", () => {
  const v = computeVerdict({ ...clean, isHoneypot: "unknown" });
  assert.equal(v.level, "safe");
  assert.equal(v.unknownCount, 1);
});

test("too much missing data caps safe at caution", () => {
  const v = computeVerdict({ ...clean, liquidityUsd: null, poolCreatedAt: null, buys: null, sells: null });
  assert.equal(v.level, "caution");
});

// --- established tokens (live: USDC, USDT, JitoSOL, mSOL, JUP, RAY) ---
test("established token with issuer-held authorities is a warning, not High risk (USDC)", () => {
  const v = computeVerdict({ ...clean, established: true, mintAuthority: "yes", freezeAuthority: "yes", top10Pct: 40.8 });
  assert.equal(v.level, "safe");
  assert.equal(v.score, 80);
  assert.equal(v.checks.find((c) => c.id === "mint_authority")?.status, "warn");
  assert.match(v.headline, /^Looks fine, but note: .*mint authority is active \(issuer-controlled\)/);
});

test("established token: concentrated holders are not penalised (JUP 64.7%, RAY 83%)", () => {
  const v = computeVerdict({ ...clean, established: true, top10Pct: 83 });
  assert.equal(v.score, 100);
  assert.equal(v.checks.find((c) => c.id === "top10_holders")?.status, "pass");
});

test("established does not excuse a honeypot or no liquidity", () => {
  assert.equal(computeVerdict({ ...clean, established: true, isHoneypot: true }).level, "high_risk");
  assert.equal(computeVerdict({ ...clean, established: true, liquidityUsd: 100, poolCreatedAt: "2026-12-09T20:00:00Z" }).level, "high_risk");
});

test("the same mint authority on a non-established token stays a serious failure", () => {
  assert.equal(computeVerdict({ ...clean, established: false, mintAuthority: "yes" }).checks.find((c) => c.id === "mint_authority")?.status, "fail");
});

test("score never goes below zero", () => {
  const v = computeVerdict({
    ...clean, mintAuthority: "x", freezeAuthority: "x", isHoneypot: true,
    liquidityUsd: 1, poolCreatedAt: "2026-12-09T23:00:00Z", top10Pct: 90, devHoldingPct: 50, buys: 1, sells: 99,
  });
  assert.equal(v.score, 0);
  assert.equal(v.level, "high_risk");
});
