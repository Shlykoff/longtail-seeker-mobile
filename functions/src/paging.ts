// No imports, so tests can load this file directly. A bad cursor or limit is a 400 the caller did cause, like HttpError.
export class PagingError extends Error {
  status = 400;
  code: string;
  constructor(code: string, message: string) {
    super(message);
    this.code = code;
  }
}

// Cursor paging for the lists the app scrolls (/rwa, /portfolio). The app treats a cursor as an opaque string:
// it hands back `nextCursor` unchanged to get the next page, and drops it when it changes the filter or pulls to refresh.
//
// A cursor is an offset into a list whose order is fixed per filter, plus the filter it was made for, so a stale or
// foreign cursor is rejected (400 bad_cursor) instead of silently returning the wrong rows.

export interface Page {
  offset: number;
}

const MAX_OFFSET = 100_000;
const MAX_CURSOR_LEN = 400;

export function encodeCursor(kind: string, scope: string, offset: number): string {
  return Buffer.from(JSON.stringify({ v: 1, k: kind, s: scope, o: offset })).toString("base64url");
}

export function decodeCursor(cursor: string | null, kind: string, scope: string): Page {
  if (cursor === null || cursor === "") return { offset: 0 };
  const bad = () => new PagingError("bad_cursor", "Cursor is invalid for this request. Start again without a cursor.");
  if (cursor.length > MAX_CURSOR_LEN) throw bad();
  let j: unknown;
  try {
    j = JSON.parse(Buffer.from(cursor, "base64url").toString("utf8"));
  } catch {
    throw bad();
  }
  const c = j as { v?: unknown; k?: unknown; s?: unknown; o?: unknown };
  if (typeof j !== "object" || j === null || c.v !== 1 || c.k !== kind || c.s !== scope) throw bad();
  if (typeof c.o !== "number" || !Number.isInteger(c.o) || c.o < 0 || c.o > MAX_OFFSET) throw bad();
  return { offset: c.o };
}

// limit absent -> def. Not an integer in 1..max -> 400.
export function parseLimit(v: string | null, def: number, max: number): number {
  if (v === null || v === "") return def;
  const n = Number(v);
  if (!Number.isInteger(n) || n < 1 || n > max) throw new PagingError("bad_limit", `limit must be a whole number from 1 to ${max}.`);
  return n;
}

// The cursor for the rows after this page, or null when this page was the last.
// total: how many rows the list has (null when unknown). Unknown total: a short page means the end.
export function nextCursor(kind: string, scope: string, offset: number, got: number, limit: number, total: number | null): string | null {
  if (got === 0) return null;
  const end = offset + got;
  if (total !== null) return end >= total ? null : encodeCursor(kind, scope, end);
  return got < limit ? null : encodeCursor(kind, scope, end);
}

// Upstream lists are fetched in fixed pages of `size`, so every client page is served from the same cached upstream responses.
// Returns the upstream pages (1-based) that cover [offset, offset + limit) and where the slice starts inside them.
export function upstreamPages(offset: number, limit: number, size: number): { pages: number[]; skip: number } {
  const first = Math.floor(offset / size) + 1;
  const last = Math.floor((offset + limit - 1) / size) + 1;
  const pages: number[] = [];
  for (let p = first; p <= last; p++) pages.push(p);
  return { pages, skip: offset - (first - 1) * size };
}
