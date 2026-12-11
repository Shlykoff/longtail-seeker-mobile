import { test } from "node:test";
import assert from "node:assert/strict";
import { hedged, raceTimeout, TtlCache } from "../src/resilient.ts";

const sleep = (ms: number) => new Promise<void>((r) => setTimeout(r, ms));
const FATAL = new Error("fatal");
const opts = { maxAttempts: 2, hedgeAfterMs: 40, retryPauseMs: 5, isFinal: (e: unknown) => e === FATAL };

test("hedge: a hung first attempt is raced by a second one", async () => {
  const t0 = Date.now();
  const v = await hedged(async (n, signal) => {
    if (n === 0) {
      await new Promise((_, rej) => signal.addEventListener("abort", () => rej(new Error("aborted"))));
    }
    return "ok";
  }, opts);
  assert.equal(v, "ok");
  assert.ok(Date.now() - t0 < 150, "answered after the hedge delay, not after the first attempt gave up");
});

test("hedge: the loser is aborted once the winner answers", async () => {
  let aborted = false;
  await hedged(async (n, signal) => {
    if (n === 0) {
      signal.addEventListener("abort", () => (aborted = true));
      await sleep(500);
      return "slow";
    }
    return "fast";
  }, opts);
  await sleep(10);
  assert.equal(aborted, true);
});

test("hedge: a fast failure is retried right away, not after the hedge delay", async () => {
  const t0 = Date.now();
  const v = await hedged(async (n) => {
    if (n === 0) throw new Error("503");
    return "ok";
  }, { ...opts, hedgeAfterMs: 500 });
  assert.equal(v, "ok");
  assert.ok(Date.now() - t0 < 200);
});

test("hedge: a final error rejects at once without a second attempt", async () => {
  let calls = 0;
  await assert.rejects(
    hedged(async () => {
      calls++;
      throw FATAL;
    }, opts),
    FATAL,
  );
  await sleep(60);
  assert.equal(calls, 1);
});

test("hedge: gives up after maxAttempts failures with the last error", async () => {
  let calls = 0;
  await assert.rejects(
    hedged(async () => {
      calls++;
      throw new Error(`boom ${calls}`);
    }, opts),
    /boom 2/,
  );
  assert.equal(calls, 2);
});

test("cache: fresh, then stale for a while, then gone", () => {
  const c = new TtlCache<string>(10, 1_000);
  c.set("k", "v", 100, 0);
  assert.deepEqual(c.get("k", 50), { value: "v", staleForMs: 0 });
  assert.deepEqual(c.get("k", 400), { value: "v", staleForMs: 300 });
  assert.equal(c.get("k", 1_200), undefined);
  assert.equal(c.size, 0);
});

test("cache: evicts the oldest write when full", () => {
  const c = new TtlCache<number>(2, 1_000);
  c.set("a", 1, 100, 0);
  c.set("b", 2, 100, 0);
  c.set("a", 3, 100, 0); // rewrite moves "a" behind "b"
  c.set("c", 4, 100, 0);
  assert.equal(c.get("b", 0), undefined);
  assert.equal(c.get("a", 0)?.value, 3);
  assert.equal(c.get("c", 0)?.value, 4);
});

test("raceTimeout: value, timeout and rejection", async () => {
  assert.equal(await raceTimeout(Promise.resolve(7), 50), 7);
  assert.equal(await raceTimeout(sleep(200).then(() => 1), 20), undefined);
  await assert.rejects(raceTimeout(Promise.reject(new Error("x")), 50), /x/);
});
