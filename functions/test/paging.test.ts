import { test } from "node:test";
import assert from "node:assert/strict";
import { decodeCursor, encodeCursor, nextCursor, parseLimit, upstreamPages } from "../src/paging.ts";
import { normalizeQuery, rank, search } from "../src/search.ts";

const codeOf = (fn: () => unknown) => {
  try {
    fn();
  } catch (e) {
    return (e as { code?: string }).code;
  }
  return undefined;
};

test("cursor: round trip, and no cursor means the start", () => {
  assert.deepEqual(decodeCursor(null, "rwa", "|"), { offset: 0 });
  assert.deepEqual(decodeCursor("", "rwa", "|"), { offset: 0 });
  assert.deepEqual(decodeCursor(encodeCursor("rwa", "stock|tsla", 90), "rwa", "stock|tsla"), { offset: 90 });
});

test("cursor: rejected for another list, another filter, or when mangled", () => {
  const c = encodeCursor("rwa", "stock|", 30);
  assert.equal(codeOf(() => decodeCursor(c, "portfolio", "stock|")), "bad_cursor");
  assert.equal(codeOf(() => decodeCursor(c, "rwa", "etf|")), "bad_cursor");
  assert.equal(codeOf(() => decodeCursor("not-a-cursor", "rwa", "stock|")), "bad_cursor");
  assert.equal(codeOf(() => decodeCursor("x".repeat(500), "rwa", "stock|")), "bad_cursor");
  const neg = Buffer.from(JSON.stringify({ v: 1, k: "rwa", s: "stock|", o: -1 })).toString("base64url");
  const frac = Buffer.from(JSON.stringify({ v: 1, k: "rwa", s: "stock|", o: 1.5 })).toString("base64url");
  const old = Buffer.from(JSON.stringify({ v: 2, k: "rwa", s: "stock|", o: 1 })).toString("base64url");
  for (const bad of [neg, frac, old]) assert.equal(codeOf(() => decodeCursor(bad, "rwa", "stock|")), "bad_cursor");
});

test("limit: default, range, and rejection", () => {
  assert.equal(parseLimit(null, 100, 100), 100);
  assert.equal(parseLimit("30", 100, 100), 30);
  for (const v of ["0", "-1", "101", "2.5", "abc"]) assert.equal(codeOf(() => parseLimit(v, 100, 100)), "bad_limit", v);
});

test("nextCursor: known total ends exactly; unknown total ends on a short page", () => {
  assert.equal(nextCursor("rwa", "s", 0, 30, 30, 90) !== null, true);
  assert.equal(nextCursor("rwa", "s", 60, 30, 30, 90), null); // last full page
  assert.equal(nextCursor("rwa", "s", 90, 8, 30, 98), null);
  assert.equal(nextCursor("rwa", "s", 0, 0, 30, null), null); // empty page
  assert.equal(nextCursor("rwa", "s", 0, 30, 30, null) !== null, true);
  assert.equal(nextCursor("rwa", "s", 0, 12, 30, null), null);
  const next = nextCursor("rwa", "s", 30, 30, 30, 1000)!;
  assert.deepEqual(decodeCursor(next, "rwa", "s"), { offset: 60 });
});

test("upstreamPages: client pages are cut from fixed upstream pages", () => {
  assert.deepEqual(upstreamPages(0, 30, 100), { pages: [1], skip: 0 });
  assert.deepEqual(upstreamPages(90, 30, 100), { pages: [1, 2], skip: 90 });
  assert.deepEqual(upstreamPages(100, 30, 100), { pages: [2], skip: 0 });
  assert.deepEqual(upstreamPages(230, 100, 100), { pages: [3, 4], skip: 30 });
  assert.deepEqual(upstreamPages(0, 100, 100), { pages: [1], skip: 0 });
});

test("paging walk: every row once, in order, last page short", () => {
  const total = 1098;
  const upstream = (p: number) => Array.from({ length: 100 }, (_, i) => (p - 1) * 100 + i).filter((n) => n < total);
  const seen: number[] = [];
  let cursor: string | null = null;
  for (let guard = 0; guard < 100; guard++) {
    const { offset } = decodeCursor(cursor, "rwa", "s");
    const { pages, skip } = upstreamPages(offset, 40, 100);
    const rows = pages.flatMap(upstream).slice(skip, skip + 40);
    seen.push(...rows);
    cursor = nextCursor("rwa", "s", offset, rows.length, 40, total);
    if (cursor === null) break;
  }
  assert.equal(seen.length, total);
  assert.deepEqual(seen, Array.from({ length: total }, (_, i) => i));
});

const rows = [
  { id: "tesla-xstock", symbol: "TSLAx", name: "Tesla xStock" },
  { id: "tesla-ondo", symbol: "TSLAon", name: "Tesla (Ondo)" },
  { id: "tsla", symbol: "TSLA", name: "Tesla Inc" },
  { id: "tesla-motors-fund", symbol: "TMF", name: "Fund of Tesla Motors" },
  { id: "apple", symbol: "AAPL", name: "Apple" },
];

test("search: exact ticker, ticker prefix, name prefix, contained; rest dropped; ties keep market-cap order", () => {
  assert.deepEqual(search(rows, "tsla").map((r) => r.id), ["tsla", "tesla-xstock", "tesla-ondo"]);
  assert.deepEqual(search(rows, "tesla").map((r) => r.id), ["tesla-xstock", "tesla-ondo", "tsla", "tesla-motors-fund"]);
  assert.deepEqual(search(rows, "motors").map((r) => r.id), ["tesla-motors-fund"]); // word of the name
  assert.deepEqual(search(rows, "ppl").map((r) => r.id), ["apple"]);
  assert.deepEqual(search(rows, "zzz"), []);
});

test("search: rank values and query normalising", () => {
  assert.equal(rank(rows[2], "tsla"), 0);
  assert.equal(rank(rows[0], "tsla"), 1);
  assert.equal(rank(rows[3], "motors"), 2);
  assert.equal(rank(rows[4], "ppl"), 3);
  assert.equal(rank(rows[4], "zzz"), -1);
  assert.equal(normalizeQuery("  TSLa   Inc "), "tsla inc");
  assert.equal(normalizeQuery(null), "");
  assert.equal(normalizeQuery("a".repeat(100)).length, 40);
});
